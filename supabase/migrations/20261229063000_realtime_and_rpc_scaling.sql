-- NekoNap — Realtime Broadcast, Single-Round-Trip RPCs & Scaling Hardening
-- Replaces unfiltered postgres_changes with user-scoped private Broadcast channels,
-- adds validated single-round-trip RPCs (sync_today_stats, get_friends_dashboard),
-- locks down direct profile updates and stat bounds, caches auth.uid() via InitPlan,
-- removes redundant UNIQUE-duplicate indexes, and adds 35-day daily_stats_sync retention.

-- ============================================================================
-- 1. Helper predicates & triggers: pin search_path and InitPlan-cache auth.uid()
-- ============================================================================

create or replace function public.guard_profile_immutable_fields()
returns trigger
language plpgsql
set search_path = public, private, pg_temp
as $$
begin
    if current_user not in ('postgres', 'supabase_admin', 'service_role')
       and coalesce((select auth.role()), '') <> 'service_role' then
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

create or replace function public.touch_updated_at()
returns trigger
language plpgsql
set search_path = public, private, pg_temp
as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

create or replace function public.is_accepted_friend(other_user_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public, private, pg_temp
as $$
    select exists (
        select 1
        from public.friendships f
        where other_user_id is not null
          and (select auth.uid()) is not null
          and f.status = 'accepted'
          and f.user_a = least((select auth.uid()), other_user_id)
          and f.user_b = greatest((select auth.uid()), other_user_id)
    );
$$;

create or replace function public.has_friend_relationship(other_user_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public, private, pg_temp
as $$
    select exists (
        select 1
        from public.friendships f
        where other_user_id is not null
          and (select auth.uid()) is not null
          and f.status in ('accepted', 'pending')
          and f.user_a = least((select auth.uid()), other_user_id)
          and f.user_b = greatest((select auth.uid()), other_user_id)
    );
$$;

revoke all on function public.is_accepted_friend(uuid) from public, anon;
revoke all on function public.has_friend_relationship(uuid) from public, anon;
grant execute on function public.is_accepted_friend(uuid) to authenticated, service_role;
grant execute on function public.has_friend_relationship(uuid) to authenticated, service_role;

-- ============================================================================
-- 2. Redundant index cleanup & retention pruning index
-- ============================================================================

-- Preserve case-normalization invariants with zero extra B-tree indexes so
-- the existing UNIQUE constraints on username and friend_code remain case-insensitive.
do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conname = 'profiles_username_lower_check'
          and conrelid = 'public.profiles'::regclass
    ) then
        alter table public.profiles
            add constraint profiles_username_lower_check
            check (username = lower(username)) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'profiles_friend_code_upper_check'
          and conrelid = 'public.profiles'::regclass
    ) then
        alter table public.profiles
            add constraint profiles_friend_code_upper_check
            check (friend_code = upper(friend_code)) not valid;
    end if;
end $$;

drop index if exists public.idx_profiles_username_lower;
drop index if exists public.idx_profiles_friend_code;

create index if not exists idx_daily_stats_stat_date
    on public.daily_stats_sync (stat_date);

-- ============================================================================
-- 3. Table CHECK constraints & column-level UPDATE lockdown on public.profiles
-- ============================================================================

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conname = 'profiles_display_name_len_check'
          and conrelid = 'public.profiles'::regclass
    ) then
        alter table public.profiles
            add constraint profiles_display_name_len_check
            check (char_length(btrim(display_name)) between 1 and 64) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'profiles_today_reels_bounds_check'
          and conrelid = 'public.profiles'::regclass
    ) then
        alter table public.profiles
            add constraint profiles_today_reels_bounds_check
            check (today_reels between 0 and 5000) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'profiles_current_streak_bounds_check'
          and conrelid = 'public.profiles'::regclass
    ) then
        alter table public.profiles
            add constraint profiles_current_streak_bounds_check
            check (current_streak between 0 and 3650) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_total_reels_bounds_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_total_reels_bounds_check
            check (total_reels between 0 and 5000) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_stat_date_floor_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_stat_date_floor_check
            check (stat_date >= date '2020-01-01') not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_ig_bounds_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_ig_bounds_check
            check (ig_reels is null or ig_reels between 0 and 5000) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_yt_bounds_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_yt_bounds_check
            check (yt_reels is null or yt_reels between 0 and 5000) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_fb_bounds_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_fb_bounds_check
            check (fb_reels is null or fb_reels between 0 and 5000) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_snap_bounds_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_snap_bounds_check
            check (snap_reels is null or snap_reels between 0 and 5000) not valid;
    end if;

    if not exists (
        select 1 from pg_constraint
        where conname = 'daily_stats_tiktok_bounds_check'
          and conrelid = 'public.daily_stats_sync'::regclass
    ) then
        alter table public.daily_stats_sync
            add constraint daily_stats_tiktok_bounds_check
            check (tiktok_reels is null or tiktok_reels between 0 and 5000) not valid;
    end if;
end $$;

-- Restrict direct PostgREST PATCH on public.profiles strictly to safe user preferences.
-- All stats updates (today_reels, daily_limit, current_streak, monk_mood, today_date)
-- must flow through the validated public.sync_today_stats(...) RPC.
revoke update on table public.profiles from authenticated;
grant update (display_name, auto_accept_friends, share_platform_breakdown)
    on table public.profiles to authenticated;

-- Also wipe historical platform breakdowns immediately if a client toggles
-- share_platform_breakdown -> false via direct PATCH on public.profiles.
create or replace function public.wipe_platform_breakdown_on_opt_out()
returns trigger
language plpgsql
security definer
set search_path = public, private, pg_temp
as $$
begin
    if new.share_platform_breakdown = false
       and old.share_platform_breakdown is distinct from false then
        update public.daily_stats_sync
        set
            ig_reels = null,
            yt_reels = null,
            fb_reels = null,
            snap_reels = null,
            tiktok_reels = null
        where user_id = new.id
          and (
              ig_reels is not null
              or yt_reels is not null
              or fb_reels is not null
              or snap_reels is not null
              or tiktok_reels is not null
          );
    end if;
    return new;
end;
$$;

revoke all on function public.wipe_platform_breakdown_on_opt_out() from public, anon, authenticated;

drop trigger if exists trg_wipe_platform_breakdown_on_opt_out on public.profiles;
create trigger trg_wipe_platform_breakdown_on_opt_out
    after update of share_platform_breakdown on public.profiles
    for each row
    when (new.share_platform_breakdown = false and old.share_platform_breakdown is distinct from false)
    execute function public.wipe_platform_breakdown_on_opt_out();

-- ============================================================================
-- 4. InitPlan-cached RLS policies on public tables
--    NOTE: After all clients migrate to get_friends_dashboard, a follow-up
--    migration can also REVOKE SELECT (friend_code, auto_accept_friends) on
--    public.profiles FROM authenticated.
-- ============================================================================

drop policy if exists "profiles_select_self_or_friend" on public.profiles;
create policy "profiles_select_self_or_friend"
    on public.profiles for select
    to authenticated
    using ((select auth.uid()) = id or public.has_friend_relationship(id));

drop policy if exists "profiles_update_self" on public.profiles;
create policy "profiles_update_self"
    on public.profiles for update
    to authenticated
    using ((select auth.uid()) = id)
    with check ((select auth.uid()) = id);

drop policy if exists "friendships_select_participant" on public.friendships;
create policy "friendships_select_participant"
    on public.friendships for select
    to authenticated
    using ((select auth.uid()) = user_a or (select auth.uid()) = user_b);

drop policy if exists "daily_stats_select_self_or_accepted_friend" on public.daily_stats_sync;
create policy "daily_stats_select_self_or_accepted_friend"
    on public.daily_stats_sync for select
    to authenticated
    using (
        (select auth.uid()) = user_id
        or (
            public.is_accepted_friend(user_id)
            and stat_date >= (current_date - 30)
        )
    );

-- Enforce dynamic +/-1 day date window and opt-in breakdown check on direct writes
-- (avoids a volatile CHECK constraint on stat_date that would break historical rows).
drop policy if exists "daily_stats_insert_self" on public.daily_stats_sync;
create policy "daily_stats_insert_self"
    on public.daily_stats_sync for insert
    to authenticated
    with check (
        (select auth.uid()) = user_id
        and stat_date between (current_date - 1) and (current_date + 1)
        and (
            (
                ig_reels is null
                and yt_reels is null
                and fb_reels is null
                and snap_reels is null
                and tiktok_reels is null
            )
            or exists (
                select 1
                from public.profiles p
                where p.id = (select auth.uid())
                  and p.share_platform_breakdown = true
            )
        )
    );

drop policy if exists "daily_stats_update_self" on public.daily_stats_sync;
create policy "daily_stats_update_self"
    on public.daily_stats_sync for update
    to authenticated
    using ((select auth.uid()) = user_id)
    with check (
        (select auth.uid()) = user_id
        and stat_date between (current_date - 1) and (current_date + 1)
        and (
            (
                ig_reels is null
                and yt_reels is null
                and fb_reels is null
                and snap_reels is null
                and tiktok_reels is null
            )
            or exists (
                select 1
                from public.profiles p
                where p.id = (select auth.uid())
                  and p.share_platform_breakdown = true
            )
        )
    );

drop policy if exists "daily_stats_delete_self" on public.daily_stats_sync;
create policy "daily_stats_delete_self"
    on public.daily_stats_sync for delete
    to authenticated
    using ((select auth.uid()) = user_id);

-- ============================================================================
-- 5. Retention pruning (35 days) + guarded pg_cron schedule
-- ============================================================================

create or replace function public.prune_old_daily_stats()
returns bigint
language plpgsql
security definer
set search_path = public, private, pg_temp
as $$
declare
    v_deleted bigint;
begin
    delete from public.daily_stats_sync
    where stat_date < (current_date - 35);
    get diagnostics v_deleted = row_count;
    return v_deleted;
end;
$$;

revoke all on function public.prune_old_daily_stats() from public, anon, authenticated;
grant execute on function public.prune_old_daily_stats() to service_role;

do $$
begin
    if exists (select 1 from pg_extension where extname = 'pg_cron')
       and to_regprocedure('cron.schedule(text,text,text)') is not null then
        if exists (select 1 from cron.job where jobname = 'nekonap-prune-daily-stats') then
            perform cron.unschedule('nekonap-prune-daily-stats');
        end if;
        perform cron.schedule(
            'nekonap-prune-daily-stats',
            '15 3 * * *',
            $cron$select public.prune_old_daily_stats();$cron$
        );
    end if;
exception when others then
    -- Keep migration succeeding on environments where pg_cron is disabled/restricted.
    raise notice 'Skipping pg_cron schedule for prune_old_daily_stats: %', sqlerrm;
end $$;

-- ============================================================================
-- 6. Replace unfiltered postgres_changes with user-scoped Realtime Broadcast
-- ============================================================================

do $$
begin
    if exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'friendships'
    ) then
        alter publication supabase_realtime drop table public.friendships;
    end if;

    if exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'profiles'
    ) then
        alter publication supabase_realtime drop table public.profiles;
    end if;

    if exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'daily_stats_sync'
    ) then
        alter publication supabase_realtime drop table public.daily_stats_sync;
    end if;
end $$;

-- Do NOT run ALTER TABLE realtime.messages ENABLE ROW LEVEL SECURITY here:
-- RLS is already enabled by Supabase and supautils rejects ownership changes (42501).
-- Clients may ONLY subscribe (SELECT) to their own private user:<uid>:friends broadcast topic.
drop policy if exists "users_receive_own_friends_broadcast" on realtime.messages;
create policy "users_receive_own_friends_broadcast"
    on realtime.messages
    for select
    to authenticated
    using (
        realtime.messages.extension = 'broadcast'
        and (select realtime.topic()) = ('user:' || (select auth.uid())::text || ':friends')
        and realtime.messages.topic = ('user:' || (select auth.uid())::text || ':friends')
    );

-- Friendships trigger: notifies ONLY the participants of accepted/pending changes.
-- For blocks, never discloses block status or blocked_by to the blocked counterparty.
create or replace function public.broadcast_friendship_changes()
returns trigger
language plpgsql
security definer
set search_path = public, private, pg_temp
as $$
declare
    v_old_safe record;
    v_null_friendship public.friendships := null;
    v_counterparty uuid;
begin
    if tg_op = 'INSERT' then
        if new.status = 'blocked' then
            if new.blocked_by is not null then
                perform realtime.broadcast_changes(
                    'user:' || new.blocked_by::text || ':friends',
                    tg_op,
                    tg_op,
                    tg_table_name,
                    tg_table_schema,
                    new,
                    v_null_friendship
                );
            end if;
        elsif new.status in ('pending', 'accepted') then
            perform realtime.broadcast_changes(
                'user:' || new.user_a::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                new,
                v_null_friendship
            );
            perform realtime.broadcast_changes(
                'user:' || new.user_b::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                new,
                v_null_friendship
            );
        end if;

    elsif tg_op = 'UPDATE' then
        if new.status is not distinct from old.status
           and new.requester_id is not distinct from old.requester_id
           and new.blocked_by is not distinct from old.blocked_by then
            return null;
        end if;

        if new.status = 'blocked' then
            if new.blocked_by is not null then
                perform realtime.broadcast_changes(
                    'user:' || new.blocked_by::text || ':friends',
                    tg_op,
                    tg_op,
                    tg_table_name,
                    tg_table_schema,
                    new,
                    old
                );

                if old.status in ('pending', 'accepted') then
                    v_counterparty := case
                        when new.blocked_by = new.user_a then new.user_b
                        else new.user_a
                    end;

                    select
                        old.user_a,
                        old.user_b,
                        old.requester_id,
                        old.status,
                        null::uuid as blocked_by,
                        old.created_at,
                        old.updated_at
                    into v_old_safe;

                    perform realtime.broadcast_changes(
                        'user:' || v_counterparty::text || ':friends',
                        'DELETE',
                        'DELETE',
                        tg_table_name,
                        tg_table_schema,
                        v_null_friendship,
                        v_old_safe
                    );
                end if;
            end if;
        else
            perform realtime.broadcast_changes(
                'user:' || new.user_a::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                new,
                old
            );
            perform realtime.broadcast_changes(
                'user:' || new.user_b::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                new,
                old
            );
        end if;

    elsif tg_op = 'DELETE' then
        if old.status = 'blocked' then
            if old.blocked_by is not null then
                perform realtime.broadcast_changes(
                    'user:' || old.blocked_by::text || ':friends',
                    tg_op,
                    tg_op,
                    tg_table_name,
                    tg_table_schema,
                    v_null_friendship,
                    old
                );
            end if;
        elsif old.status in ('pending', 'accepted') then
            perform realtime.broadcast_changes(
                'user:' || old.user_a::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                v_null_friendship,
                old
            );
            perform realtime.broadcast_changes(
                'user:' || old.user_b::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                v_null_friendship,
                old
            );
        end if;
    end if;

    return null;
end;
$$;

revoke all on function public.broadcast_friendship_changes() from public, anon, authenticated;

drop trigger if exists trg_broadcast_friendship_changes on public.friendships;
create trigger trg_broadcast_friendship_changes
    after insert or update or delete on public.friendships
    for each row
    execute function public.broadcast_friendship_changes();

-- Profiles trigger: notifies ONLY accepted friends when friend-visible fields change.
-- Strips friend_code and auto_accept_friends from the broadcast payload and skips
-- private-only edits or pure updated_at heartbeats.
create or replace function public.broadcast_profile_changes()
returns trigger
language plpgsql
security definer
set search_path = public, private, pg_temp
as $$
declare
    v_friend_id uuid;
    v_new_safe record;
    v_old_safe record;
begin
    if tg_op <> 'UPDATE' then
        return null;
    end if;

    if new.display_name is not distinct from old.display_name
       and new.share_platform_breakdown is not distinct from old.share_platform_breakdown
       and new.monk_mood is not distinct from old.monk_mood
       and new.daily_limit is not distinct from old.daily_limit
       and new.current_streak is not distinct from old.current_streak
       and new.today_reels is not distinct from old.today_reels
       and new.today_date is not distinct from old.today_date then
        return null;
    end if;

    select
        new.id,
        new.username,
        new.display_name,
        new.share_platform_breakdown,
        new.monk_mood,
        new.daily_limit,
        new.current_streak,
        new.today_reels,
        new.today_date,
        new.updated_at
    into v_new_safe;

    select
        old.id,
        old.username,
        old.display_name,
        old.share_platform_breakdown,
        old.monk_mood,
        old.daily_limit,
        old.current_streak,
        old.today_reels,
        old.today_date,
        old.updated_at
    into v_old_safe;

    for v_friend_id in
        select f.user_b
        from public.friendships f
        where f.user_a = new.id
          and f.status = 'accepted'
        union all
        select f.user_a
        from public.friendships f
        where f.user_b = new.id
          and f.status = 'accepted'
    loop
        perform realtime.broadcast_changes(
            'user:' || v_friend_id::text || ':friends',
            tg_op,
            tg_op,
            tg_table_name,
            tg_table_schema,
            v_new_safe,
            v_old_safe
        );
    end loop;

    return null;
end;
$$;

revoke all on function public.broadcast_profile_changes() from public, anon, authenticated;

drop trigger if exists trg_broadcast_profile_changes on public.profiles;
create trigger trg_broadcast_profile_changes
    after update on public.profiles
    for each row
    execute function public.broadcast_profile_changes();

-- Daily stats trigger: notifies ONLY accepted friends for rows inside the active
-- 7-day leaderboard window (+1 day timezone buffer) so 35-day pruning emits 0 events.
create or replace function public.broadcast_daily_stats_changes()
returns trigger
language plpgsql
security definer
set search_path = public, private, pg_temp
as $$
declare
    v_owner_id uuid;
    v_stat_date date;
    v_friend_id uuid;
    v_null_stats public.daily_stats_sync := null;
begin
    if tg_op = 'DELETE' then
        v_owner_id := old.user_id;
        v_stat_date := old.stat_date;
    else
        v_owner_id := new.user_id;
        v_stat_date := new.stat_date;

        if tg_op = 'UPDATE'
           and new.total_reels is not distinct from old.total_reels
           and new.daily_limit is not distinct from old.daily_limit
           and new.ig_reels is not distinct from old.ig_reels
           and new.yt_reels is not distinct from old.yt_reels
           and new.fb_reels is not distinct from old.fb_reels
           and new.snap_reels is not distinct from old.snap_reels
           and new.tiktok_reels is not distinct from old.tiktok_reels then
            return null;
        end if;
    end if;

    if v_stat_date < (current_date - 8) then
        return null;
    end if;

    for v_friend_id in
        select f.user_b
        from public.friendships f
        where f.user_a = v_owner_id
          and f.status = 'accepted'
        union all
        select f.user_a
        from public.friendships f
        where f.user_b = v_owner_id
          and f.status = 'accepted'
    loop
        if tg_op = 'INSERT' then
            perform realtime.broadcast_changes(
                'user:' || v_friend_id::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                new,
                v_null_stats
            );
        elsif tg_op = 'UPDATE' then
            perform realtime.broadcast_changes(
                'user:' || v_friend_id::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                new,
                old
            );
        else
            perform realtime.broadcast_changes(
                'user:' || v_friend_id::text || ':friends',
                tg_op,
                tg_op,
                tg_table_name,
                tg_table_schema,
                v_null_stats,
                old
            );
        end if;
    end loop;

    return null;
end;
$$;

revoke all on function public.broadcast_daily_stats_changes() from public, anon, authenticated;

drop trigger if exists trg_broadcast_daily_stats_changes on public.daily_stats_sync;
create trigger trg_broadcast_daily_stats_changes
    after insert or update or delete on public.daily_stats_sync
    for each row
    execute function public.broadcast_daily_stats_changes();

-- ============================================================================
-- 7. Single-round-trip validated RPCs
-- ============================================================================

create or replace function public.sync_today_stats(
    p_stat_date date,
    p_total_reels int,
    p_daily_limit int,
    p_current_streak int,
    p_monk_mood text,
    p_share_breakdown boolean,
    p_ig int default null,
    p_yt int default null,
    p_fb int default null,
    p_snap int default null,
    p_tiktok int default null
)
returns jsonb
language plpgsql
security definer
set search_path = public, private, pg_temp
as $$
declare
    v_user_id uuid := (select auth.uid());
    v_share boolean := coalesce(p_share_breakdown, false);
    v_ig int;
    v_yt int;
    v_fb int;
    v_snap int;
    v_tiktok int;
    v_wiped_rows bigint := 0;
    v_now timestamptz := now();
begin
    if v_user_id is null then
        raise exception 'Sign in required' using errcode = '42501';
    end if;

    if p_stat_date is null
       or p_stat_date < (current_date - 1)
       or p_stat_date > (current_date + 1) then
        raise exception 'stat_date must be between % and %',
            (current_date - 1), (current_date + 1)
            using errcode = '22023';
    end if;

    if p_total_reels is null or p_total_reels < 0 or p_total_reels > 5000 then
        raise exception 'total_reels must be between 0 and 5000' using errcode = '22023';
    end if;

    if p_daily_limit is null or p_daily_limit < 1 or p_daily_limit > 5000 then
        raise exception 'daily_limit must be between 1 and 5000' using errcode = '22023';
    end if;

    if p_current_streak is null or p_current_streak < 0 or p_current_streak > 3650 then
        raise exception 'current_streak must be between 0 and 3650' using errcode = '22023';
    end if;

    if p_monk_mood is null
       or p_monk_mood not in ('HEALTHY', 'WORRIED', 'TIRED', 'DROOPY', 'ROTTED') then
        raise exception 'Invalid monk_mood' using errcode = '22023';
    end if;

    if v_share then
        if (p_ig is not null and (p_ig < 0 or p_ig > 5000))
           or (p_yt is not null and (p_yt < 0 or p_yt > 5000))
           or (p_fb is not null and (p_fb < 0 or p_fb > 5000))
           or (p_snap is not null and (p_snap < 0 or p_snap > 5000))
           or (p_tiktok is not null and (p_tiktok < 0 or p_tiktok > 5000)) then
            raise exception 'Platform reel counts must be between 0 and 5000' using errcode = '22023';
        end if;
        v_ig := p_ig;
        v_yt := p_yt;
        v_fb := p_fb;
        v_snap := p_snap;
        v_tiktok := p_tiktok;
    else
        v_ig := null;
        v_yt := null;
        v_fb := null;
        v_snap := null;
        v_tiktok := null;

        -- Wipe existing historical platform breakdowns BEFORE flipping profiles so
        -- v_wiped_rows reflects the exact number of scrubbed rows and the opt-out
        -- trigger performs zero duplicate work.
        update public.daily_stats_sync
        set
            ig_reels = null,
            yt_reels = null,
            fb_reels = null,
            snap_reels = null,
            tiktok_reels = null
        where user_id = v_user_id
          and (
              ig_reels is not null
              or yt_reels is not null
              or fb_reels is not null
              or snap_reels is not null
              or tiktok_reels is not null
          );
        get diagnostics v_wiped_rows = row_count;
    end if;

    -- Update profile atomically; avoid regressing today's counters on a late
    -- flush of yesterday's row (current_date - 1).
    update public.profiles
    set
        share_platform_breakdown = v_share,
        monk_mood = case when p_stat_date >= today_date then p_monk_mood else monk_mood end,
        daily_limit = case when p_stat_date >= today_date then p_daily_limit else daily_limit end,
        current_streak = case when p_stat_date >= today_date then p_current_streak else current_streak end,
        today_reels = case when p_stat_date >= today_date then p_total_reels else today_reels end,
        today_date = case when p_stat_date >= today_date then p_stat_date else today_date end,
        updated_at = v_now
    where id = v_user_id;

    if not found then
        raise exception 'Profile not found' using errcode = 'P0002';
    end if;

    -- Upsert ONLY the single row for p_stat_date (no 7-day re-upserts).
    insert into public.daily_stats_sync (
        user_id,
        stat_date,
        total_reels,
        daily_limit,
        ig_reels,
        yt_reels,
        fb_reels,
        snap_reels,
        tiktok_reels,
        synced_at
    ) values (
        v_user_id,
        p_stat_date,
        p_total_reels,
        p_daily_limit,
        v_ig,
        v_yt,
        v_fb,
        v_snap,
        v_tiktok,
        v_now
    )
    on conflict (user_id, stat_date) do update
    set
        total_reels = excluded.total_reels,
        daily_limit = excluded.daily_limit,
        ig_reels = excluded.ig_reels,
        yt_reels = excluded.yt_reels,
        fb_reels = excluded.fb_reels,
        snap_reels = excluded.snap_reels,
        tiktok_reels = excluded.tiktok_reels,
        synced_at = v_now
    where
        public.daily_stats_sync.total_reels is distinct from excluded.total_reels
        or public.daily_stats_sync.daily_limit is distinct from excluded.daily_limit
        or public.daily_stats_sync.ig_reels is distinct from excluded.ig_reels
        or public.daily_stats_sync.yt_reels is distinct from excluded.yt_reels
        or public.daily_stats_sync.fb_reels is distinct from excluded.fb_reels
        or public.daily_stats_sync.snap_reels is distinct from excluded.snap_reels
        or public.daily_stats_sync.tiktok_reels is distinct from excluded.tiktok_reels
        or public.daily_stats_sync.synced_at < v_now - interval '5 minutes';

    -- Opportunistic pruning fallback if pg_cron is unavailable.
    if random() < 0.01 then
        perform public.prune_old_daily_stats();
    end if;

    return jsonb_build_object(
        'ok', true,
        'stat_date', p_stat_date,
        'share_platform_breakdown', v_share,
        'wiped_rows', v_wiped_rows,
        'synced_at', v_now
    );
end;
$$;

revoke all on function public.sync_today_stats(date, int, int, int, text, boolean, int, int, int, int, int)
    from public, anon;
grant execute on function public.sync_today_stats(date, int, int, int, text, boolean, int, int, int, int, int)
    to authenticated;

create or replace function public.get_friends_dashboard(
    p_from_date date default (current_date - 6)
)
returns jsonb
language plpgsql
stable
security definer
set search_path = public, private, pg_temp
as $$
declare
    v_user_id uuid := (select auth.uid());
    v_from_date date;
    v_my_profile jsonb;
    v_accepted jsonb;
    v_incoming jsonb;
    v_outgoing jsonb;
begin
    if v_user_id is null then
        raise exception 'Sign in required' using errcode = '42501';
    end if;

    -- Cap friend history lookup at 30 days to match RLS visibility and bound payload size.
    v_from_date := greatest(coalesce(p_from_date, current_date - 6), current_date - 30);

    select jsonb_build_object(
        'id', p.id,
        'username', p.username,
        'display_name', p.display_name,
        'friend_code', p.friend_code,
        'auto_accept_friends', p.auto_accept_friends,
        'share_platform_breakdown', p.share_platform_breakdown,
        'monk_mood', p.monk_mood,
        'daily_limit', p.daily_limit,
        'current_streak', p.current_streak,
        'today_reels', p.today_reels,
        'today_date', p.today_date,
        'updated_at', p.updated_at
    )
    into v_my_profile
    from public.profiles p
    where p.id = v_user_id;

    if v_my_profile is null then
        raise exception 'Profile not found' using errcode = 'P0002';
    end if;

    -- Accepted friends: safe public fields + 7-day stats (NEVER friend_code or auto_accept_friends).
    -- Platform columns are also masked to null at read time when share_platform_breakdown is false.
    select coalesce(
        jsonb_agg(
            jsonb_build_object(
                'id', f_row.id,
                'username', f_row.username,
                'display_name', f_row.display_name,
                'share_platform_breakdown', f_row.share_platform_breakdown,
                'monk_mood', f_row.monk_mood,
                'daily_limit', f_row.daily_limit,
                'current_streak', f_row.current_streak,
                'today_reels', f_row.today_reels,
                'today_date', f_row.today_date,
                'updated_at', f_row.updated_at,
                'week_history', f_row.week_history
            )
            order by f_row.username asc
        ),
        '[]'::jsonb
    )
    into v_accepted
    from (
        select
            p.id,
            p.username,
            p.display_name,
            p.share_platform_breakdown,
            p.monk_mood,
            p.daily_limit,
            p.current_streak,
            p.today_reels,
            p.today_date,
            p.updated_at,
            coalesce(
                (
                    select jsonb_agg(
                        jsonb_build_object(
                            'user_id', s.user_id,
                            'stat_date', s.stat_date,
                            'total_reels', s.total_reels,
                            'daily_limit', s.daily_limit,
                            'ig_reels', case when p.share_platform_breakdown then s.ig_reels else null end,
                            'yt_reels', case when p.share_platform_breakdown then s.yt_reels else null end,
                            'fb_reels', case when p.share_platform_breakdown then s.fb_reels else null end,
                            'snap_reels', case when p.share_platform_breakdown then s.snap_reels else null end,
                            'tiktok_reels', case when p.share_platform_breakdown then s.tiktok_reels else null end,
                            'synced_at', s.synced_at
                        )
                        order by s.stat_date asc
                    )
                    from public.daily_stats_sync s
                    where s.user_id = p.id
                      and s.stat_date >= v_from_date
                      and s.stat_date <= (current_date + 1)
                ),
                '[]'::jsonb
            ) as week_history
        from (
            select f.user_b as friend_id
            from public.friendships f
            where f.user_a = v_user_id
              and f.status = 'accepted'
            union all
            select f.user_a as friend_id
            from public.friendships f
            where f.user_b = v_user_id
              and f.status = 'accepted'
        ) af
        join public.profiles p on p.id = af.friend_id
    ) f_row;

    -- Pending incoming requests: strictly minimal public identity only.
    -- NEVER exposes friend_code, auto_accept_friends, or usage stats.
    select coalesce(
        jsonb_agg(
            jsonb_build_object(
                'id', p.id,
                'username', p.username,
                'display_name', p.display_name
            )
            order by p.username asc
        ),
        '[]'::jsonb
    )
    into v_incoming
    from (
        select f.user_b as other_id
        from public.friendships f
        where f.user_a = v_user_id
          and f.status = 'pending'
          and f.requester_id <> v_user_id
        union all
        select f.user_a as other_id
        from public.friendships f
        where f.user_b = v_user_id
          and f.status = 'pending'
          and f.requester_id <> v_user_id
    ) req
    join public.profiles p on p.id = req.other_id;

    -- Pending outgoing requests: strictly minimal public identity only.
    -- NEVER exposes friend_code, auto_accept_friends, or usage stats.
    select coalesce(
        jsonb_agg(
            jsonb_build_object(
                'id', p.id,
                'username', p.username,
                'display_name', p.display_name
            )
            order by p.username asc
        ),
        '[]'::jsonb
    )
    into v_outgoing
    from (
        select f.user_b as other_id
        from public.friendships f
        where f.user_a = v_user_id
          and f.status = 'pending'
          and f.requester_id = v_user_id
        union all
        select f.user_a as other_id
        from public.friendships f
        where f.user_b = v_user_id
          and f.status = 'pending'
          and f.requester_id = v_user_id
    ) req
    join public.profiles p on p.id = req.other_id;

    return jsonb_build_object(
        'my_profile', v_my_profile,
        'accepted_friends', v_accepted,
        'incoming_requests', v_incoming,
        'outgoing_requests', v_outgoing
    );
end;
$$;

revoke all on function public.get_friends_dashboard(date) from public, anon;
grant execute on function public.get_friends_dashboard(date) to authenticated;
