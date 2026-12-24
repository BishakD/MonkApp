-- Monk App — Friends Feature Schema (Supabase Free Tier / Postgres)
-- Run this in Supabase Dashboard -> SQL Editor (or `supabase db push`).
-- Zero email/phone/OAuth exposed to users; Edge Functions manage auth mapping & friend codes.

create extension if not exists pgcrypto;

-- 1. Private schema (completely inaccessible to anon/authenticated clients)
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
grant usage on schema private to service_role;

create table if not exists private.account_credentials (
    user_id uuid primary key references auth.users(id) on delete cascade,
    username_lower text not null unique,
    synthetic_email text not null unique,
    recovery_key_hash text not null,
    failed_resets int not null default 0,
    reset_locked_until timestamptz,
    failed_logins int not null default 0,
    login_locked_until timestamptz,
    created_at timestamptz not null default now()
);
revoke all on table private.account_credentials from public, anon, authenticated;
grant all on table private.account_credentials to service_role;

-- Bcrypt helpers inside Postgres (reliable on Edge Runtime, zero WASM issues)
create or replace function private.hash_secret(raw_value text)
returns text
language sql
security definer
set search_path = public, extensions
as $$
    select crypt(raw_value, gen_salt('bf', 10));
$$;

create or replace function private.verify_secret(raw_value text, expected_hash text)
returns boolean
language sql
security definer
set search_path = public, extensions
as $$
    select crypt(raw_value, expected_hash) = expected_hash;
$$;

revoke all on function private.hash_secret(text) from public, anon, authenticated;
revoke all on function private.verify_secret(text, text) from public, anon, authenticated;
grant execute on function private.hash_secret(text) to service_role;
grant execute on function private.verify_secret(text, text) to service_role;

-- Expose RPC wrappers in public schema locked strictly to service_role so supabase-js `.rpc()` can call them
create or replace function public.monk_create_account_creds(
    p_user_id uuid,
    p_username_lower text,
    p_synthetic_email text,
    p_recovery_key text
)
returns void
language plpgsql
security definer
set search_path = private, public, extensions
as $$
begin
    insert into private.account_credentials (
        user_id, username_lower, synthetic_email, recovery_key_hash
    ) values (
        p_user_id, p_username_lower, p_synthetic_email, crypt(p_recovery_key, gen_salt('bf', 10))
    );
end;
$$;

create or replace function public.monk_lookup_creds(p_username_lower text)
returns table (
    user_id uuid,
    synthetic_email text,
    failed_logins int,
    login_locked_until timestamptz,
    failed_resets int,
    reset_locked_until timestamptz
)
language sql
security definer
set search_path = private, public
as $$
    select
        c.user_id,
        c.synthetic_email,
        c.failed_logins,
        c.login_locked_until,
        c.failed_resets,
        c.reset_locked_until
    from private.account_credentials c
    where c.username_lower = p_username_lower
    limit 1;
$$;

create or replace function public.monk_username_exists(p_username_lower text)
returns boolean
language sql
security definer
set search_path = private, public
as $$
    select exists(select 1 from private.account_credentials where username_lower = p_username_lower);
$$;

create or replace function public.monk_record_login_result(p_user_id uuid, p_success boolean)
returns void
language plpgsql
security definer
set search_path = private, public
as $$
begin
    if p_success then
        update private.account_credentials
        set failed_logins = 0, login_locked_until = null
        where user_id = p_user_id;
    else
        update private.account_credentials
        set
            failed_logins = failed_logins + 1,
            login_locked_until = case
                when failed_logins + 1 >= 8 then now() + interval '15 minutes'
                else login_locked_until
            end
        where user_id = p_user_id;
    end if;
end;
$$;

create or replace function public.monk_verify_and_rotate_recovery(
    p_user_id uuid,
    p_recovery_key text,
    p_new_recovery_key text
)
returns boolean
language plpgsql
security definer
set search_path = private, public, extensions
as $$
declare
    v_hash text;
    v_failed int;
    v_locked timestamptz;
begin
    select recovery_key_hash, failed_resets, reset_locked_until
    into v_hash, v_failed, v_locked
    from private.account_credentials
    where user_id = p_user_id
    for update;

    if v_hash is null then
        return false;
    end if;
    if v_locked is not null and v_locked > now() then
        return false;
    end if;

    if crypt(p_recovery_key, v_hash) = v_hash then
        update private.account_credentials
        set
            recovery_key_hash = crypt(p_new_recovery_key, gen_salt('bf', 10)),
            failed_resets = 0,
            reset_locked_until = null,
            failed_logins = 0,
            login_locked_until = null
        where user_id = p_user_id;
        return true;
    else
        update private.account_credentials
        set
            failed_resets = v_failed + 1,
            reset_locked_until = case
                when v_failed + 1 >= 5 then now() + interval '30 minutes'
                else reset_locked_until
            end
        where user_id = p_user_id;
        return false;
    end if;
end;
$$;

revoke all on function public.monk_create_account_creds(uuid, text, text, text) from public, anon, authenticated;
revoke all on function public.monk_lookup_creds(text) from public, anon, authenticated;
revoke all on function public.monk_username_exists(text) from public, anon, authenticated;
revoke all on function public.monk_record_login_result(uuid, boolean) from public, anon, authenticated;
revoke all on function public.monk_verify_and_rotate_recovery(uuid, text, text) from public, anon, authenticated;
grant execute on function public.monk_create_account_creds(uuid, text, text, text) to service_role;
grant execute on function public.monk_lookup_creds(text) to service_role;
grant execute on function public.monk_username_exists(text) to service_role;
grant execute on function public.monk_record_login_result(uuid, boolean) to service_role;
grant execute on function public.monk_verify_and_rotate_recovery(uuid, text, text) to service_role;

-- 2. Public profiles (non-sensitive display fields only; strict RLS)
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    username text not null unique,
    display_name text not null,
    friend_code text not null unique,
    auto_accept_friends boolean not null default false,
    share_platform_breakdown boolean not null default false,
    monk_mood text not null default 'HEALTHY'
        check (monk_mood in ('HEALTHY', 'WORRIED', 'TIRED', 'DROOPY', 'ROTTED')),
    daily_limit int not null default 10 check (daily_limit between 1 and 5000),
    current_streak int not null default 0 check (current_streak >= 0),
    today_reels int not null default 0 check (today_reels >= 0),
    today_date date not null default current_date,
    updated_at timestamptz not null default now()
);

create unique index if not exists idx_profiles_username_lower on public.profiles (lower(username));
create unique index if not exists idx_profiles_friend_code on public.profiles (upper(friend_code));

-- Guard: clients cannot directly change username or friend_code via PostgREST PATCH
create or replace function public.guard_profile_immutable_fields()
returns trigger
language plpgsql
as $$
begin
    if current_user not in ('postgres', 'service_role') and coalesce(auth.role(), '') <> 'service_role' then
        if new.username is distinct from old.username then
            raise exception 'username cannot be changed directly';
        end if;
        if new.friend_code is distinct from old.friend_code then
            raise exception 'friend_code must be rotated via edge function';
        end if;
    end if;
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists trg_guard_profile_immutable on public.profiles;
create trigger trg_guard_profile_immutable
    before update on public.profiles
    for each row execute function public.guard_profile_immutable_fields();

-- 3. Symmetric friendships table (canonical ordering user_a < user_b prevents duplicates)
create table if not exists public.friendships (
    user_a uuid not null references auth.users(id) on delete cascade,
    user_b uuid not null references auth.users(id) on delete cascade,
    requester_id uuid not null references auth.users(id) on delete cascade,
    status text not null check (status in ('pending', 'accepted', 'blocked')),
    blocked_by uuid references auth.users(id) on delete set null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    primary key (user_a, user_b),
    check (user_a < user_b),
    check (requester_id = user_a or requester_id = user_b)
);

create index if not exists idx_friendships_user_a on public.friendships (user_a, status);
create index if not exists idx_friendships_user_b on public.friendships (user_b, status);

create or replace function public.touch_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists trg_friendships_updated_at on public.friendships;
create trigger trg_friendships_updated_at
    before update on public.friendships
    for each row execute function public.touch_updated_at();

-- 4. Derived daily reel counts synced by client (no screen content, captions, or usernames of videos)
create table if not exists public.daily_stats_sync (
    user_id uuid not null references auth.users(id) on delete cascade,
    stat_date date not null,
    total_reels int not null default 0 check (total_reels >= 0),
    daily_limit int not null default 10 check (daily_limit between 1 and 5000),
    ig_reels int check (ig_reels is null or ig_reels >= 0),
    yt_reels int check (yt_reels is null or yt_reels >= 0),
    fb_reels int check (fb_reels is null or fb_reels >= 0),
    snap_reels int check (snap_reels is null or snap_reels >= 0),
    tiktok_reels int check (tiktok_reels is null or tiktok_reels >= 0),
    synced_at timestamptz not null default now(),
    primary key (user_id, stat_date)
);

create index if not exists idx_daily_stats_user_date on public.daily_stats_sync (user_id, stat_date desc);

-- 5. Enable Row Level Security (RLS) everywhere
alter table public.profiles enable row level security;
alter table public.friendships enable row level security;
alter table public.daily_stats_sync enable row level security;

-- Helper predicates to keep RLS clean and readable
create or replace function public.is_accepted_friend(other_user_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1 from public.friendships f
        where f.status = 'accepted'
          and f.user_a = least(auth.uid(), other_user_id)
          and f.user_b = greatest(auth.uid(), other_user_id)
    );
$$;

create or replace function public.has_friend_relationship(other_user_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1 from public.friendships f
        where f.status in ('accepted', 'pending')
          and f.user_a = least(auth.uid(), other_user_id)
          and f.user_b = greatest(auth.uid(), other_user_id)
    );
$$;

-- profiles policies
drop policy if exists "profiles_select_self_or_friend" on public.profiles;
create policy "profiles_select_self_or_friend"
    on public.profiles for select
    using (auth.uid() = id or public.has_friend_relationship(id));

drop policy if exists "profiles_update_self" on public.profiles;
create policy "profiles_update_self"
    on public.profiles for update
    using (auth.uid() = id)
    with check (auth.uid() = id);

-- friendships policies (read-only for clients; mutations go exclusively through Edge Functions)
drop policy if exists "friendships_select_participant" on public.friendships;
create policy "friendships_select_participant"
    on public.friendships for select
    using (auth.uid() = user_a or auth.uid() = user_b);

-- daily_stats_sync policies
drop policy if exists "daily_stats_select_self_or_accepted_friend" on public.daily_stats_sync;
create policy "daily_stats_select_self_or_accepted_friend"
    on public.daily_stats_sync for select
    using (
        auth.uid() = user_id
        or (
            public.is_accepted_friend(user_id)
            and stat_date >= (current_date - 30)
        )
    );

drop policy if exists "daily_stats_insert_self" on public.daily_stats_sync;
create policy "daily_stats_insert_self"
    on public.daily_stats_sync for insert
    with check (auth.uid() = user_id);

drop policy if exists "daily_stats_update_self" on public.daily_stats_sync;
create policy "daily_stats_update_self"
    on public.daily_stats_sync for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "daily_stats_delete_self" on public.daily_stats_sync;
create policy "daily_stats_delete_self"
    on public.daily_stats_sync for delete
    using (auth.uid() = user_id);

-- 6. Explicit role GRANTs (RLS above controls row visibility; GRANTs allow role access)
grant usage on schema public to anon, authenticated, service_role;

revoke all on table public.profiles from anon;
revoke all on table public.friendships from anon;
revoke all on table public.daily_stats_sync from anon;

grant select, update on table public.profiles to authenticated;
grant select on table public.friendships to authenticated;
grant select, insert, update, delete on table public.daily_stats_sync to authenticated;

grant all on table public.profiles to service_role;
grant all on table public.friendships to service_role;
grant all on table public.daily_stats_sync to service_role;

revoke all on function public.is_accepted_friend(uuid) from public, anon;
revoke all on function public.has_friend_relationship(uuid) from public, anon;
grant execute on function public.is_accepted_friend(uuid) to authenticated, service_role;
grant execute on function public.has_friend_relationship(uuid) to authenticated, service_role;

-- 7. Enable Supabase Realtime instant push for friend requests & leaderboard updates
do $$
begin
    alter publication supabase_realtime add table public.friendships;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.profiles;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.daily_stats_sync;
exception when duplicate_object then null;
end $$;
