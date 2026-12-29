-- NekoNap — Security Hardening Migration
-- Fixes:
--   1. Expired lockout counters reset cleanly instead of immediately re-locking on one typo.
--   2. Two-phase recovery key verification & compare-and-swap rotation so failed password
--      updates never burn the caller's existing recovery key.
--   3. Lightweight IP-based rate limiting table + atomic RPC for unauthenticated endpoints.
--   4. Fixed cost-10 bcrypt dummy check RPC for login/reset timing equalization.

-- 1. Lightweight rate limiting storage (inaccessible to anon/authenticated clients)
create table if not exists private.rate_limits (
    rate_key text primary key,
    window_start timestamptz not null default now(),
    window_end timestamptz not null,
    hit_count int not null default 1 check (hit_count >= 1)
);

create index if not exists idx_rate_limits_window_end
    on private.rate_limits (window_end);

revoke all on table private.rate_limits from public, anon, authenticated;
grant all on table private.rate_limits to service_role;

create or replace function public.monk_check_rate_limit(
    p_bucket text,
    p_client_key text,
    p_max_requests int,
    p_window_seconds int
)
returns table (
    allowed boolean,
    retry_after_seconds int
)
language plpgsql
security definer
set search_path = private, public, extensions
as $$
declare
    v_now timestamptz := now();
    v_bucket text;
    v_hash text;
    v_window interval;
    v_hit_count int;
    v_window_end timestamptz;
begin
    if coalesce(p_max_requests, 0) <= 0 or coalesce(p_window_seconds, 0) <= 0 then
        return query select false, greatest(1, coalesce(p_window_seconds, 1));
        return;
    end if;

    -- Opportunistic cleanup keeps table bounded without needing pg_cron.
    if random() < 0.05 then
        delete from private.rate_limits
        where window_end < v_now - interval '1 hour';
    end if;

    v_bucket := coalesce(nullif(trim(p_bucket), ''), 'default');
    -- Store SHA-256 hash of client key (IP) so raw client IP addresses are not persisted.
    v_hash := v_bucket || ':' || encode(digest(coalesce(p_client_key, 'unknown'), 'sha256'), 'hex');
    v_window := make_interval(secs => p_window_seconds);

    insert into private.rate_limits as rl (rate_key, window_start, window_end, hit_count)
    values (v_hash, v_now, v_now + v_window, 1)
    on conflict (rate_key) do update
    set
        window_start = case
            when rl.window_end <= v_now then v_now
            else rl.window_start
        end,
        window_end = case
            when rl.window_end <= v_now then v_now + v_window
            else rl.window_end
        end,
        hit_count = case
            when rl.window_end <= v_now then 1
            else rl.hit_count + 1
        end
    returning rl.hit_count, rl.window_end
    into v_hit_count, v_window_end;

    if v_hit_count <= p_max_requests then
        return query select true, 0;
    else
        return query select false, greatest(1, ceil(extract(epoch from (v_window_end - v_now)))::int);
    end if;
end;
$$;

-- 2. Fix login lockout counter reset when previous lockout window has expired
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
            failed_logins = case
                when login_locked_until is not null and login_locked_until <= now() then 1
                when login_locked_until is not null and login_locked_until > now() then failed_logins
                else failed_logins + 1
            end,
            login_locked_until = case
                when login_locked_until is not null and login_locked_until <= now() then null
                when login_locked_until is not null and login_locked_until > now() then login_locked_until
                when failed_logins + 1 >= 8 then now() + interval '15 minutes'
                else null
            end
        where user_id = p_user_id;
    end if;
end;
$$;

-- 3. Phase 1: verify recovery key WITHOUT overwriting recovery_key_hash
create or replace function public.monk_verify_recovery_only(
    p_user_id uuid,
    p_recovery_key text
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
    v_next_failed int;
begin
    if p_user_id is null or coalesce(p_recovery_key, '') = '' then
        return false;
    end if;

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
        if v_failed > 0 or v_locked is not null then
            update private.account_credentials
            set failed_resets = 0, reset_locked_until = null
            where user_id = p_user_id;
        end if;
        return true;
    else
        v_next_failed := case
            when v_locked is not null and v_locked <= now() then 1
            else v_failed + 1
        end;
        update private.account_credentials
        set
            failed_resets = v_next_failed,
            reset_locked_until = case
                when v_next_failed >= 5 then now() + interval '30 minutes'
                else null
            end
        where user_id = p_user_id;
        return false;
    end if;
end;
$$;

-- 4. Phase 2: rotate recovery key ONLY after auth password update succeeds (compare-and-swap)
create or replace function public.monk_commit_recovery_rotation(
    p_user_id uuid,
    p_expected_recovery_key text,
    p_new_recovery_key text
)
returns boolean
language plpgsql
security definer
set search_path = private, public, extensions
as $$
declare
    v_hash text;
begin
    if p_user_id is null
       or coalesce(p_expected_recovery_key, '') = ''
       or coalesce(p_new_recovery_key, '') = '' then
        return false;
    end if;

    select recovery_key_hash
    into v_hash
    from private.account_credentials
    where user_id = p_user_id
    for update;

    if v_hash is null or crypt(p_expected_recovery_key, v_hash) is distinct from v_hash then
        return false;
    end if;

    update private.account_credentials
    set
        recovery_key_hash = crypt(p_new_recovery_key, gen_salt('bf', 10)),
        failed_resets = 0,
        reset_locked_until = null,
        failed_logins = 0,
        login_locked_until = null
    where user_id = p_user_id;

    return true;
end;
$$;

-- 5. Keep legacy RPC patched with the same expired-lockout reset fix for zero-downtime rollout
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
    v_next_failed int;
begin
    if p_user_id is null
       or coalesce(p_recovery_key, '') = ''
       or coalesce(p_new_recovery_key, '') = '' then
        return false;
    end if;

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
        v_next_failed := case
            when v_locked is not null and v_locked <= now() then 1
            else v_failed + 1
        end;
        update private.account_credentials
        set
            failed_resets = v_next_failed,
            reset_locked_until = case
                when v_next_failed >= 5 then now() + interval '30 minutes'
                else null
            end
        where user_id = p_user_id;
        return false;
    end if;
end;
$$;

-- 6. Dummy cost-10 bcrypt check to equalize timing when a username does not exist
create or replace function public.monk_dummy_password_check(p_input text)
returns void
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
    -- Syntactically canonical random cost-10 bcrypt digest (no real secret behind it).
    v_dummy_hash constant text := '$2a$10$dpBbkl6R8TivvTj1gYwH8uqriFRpU8tqjH.2n18.pm0r0AC00k4YO';
begin
    perform crypt(left(coalesce(p_input, ''), 72), v_dummy_hash);
end;
$$;

-- Strict RPC privileges: service_role only
revoke all on function public.monk_check_rate_limit(text, text, int, int) from public, anon, authenticated;
revoke all on function public.monk_record_login_result(uuid, boolean) from public, anon, authenticated;
revoke all on function public.monk_verify_recovery_only(uuid, text) from public, anon, authenticated;
revoke all on function public.monk_commit_recovery_rotation(uuid, text, text) from public, anon, authenticated;
revoke all on function public.monk_verify_and_rotate_recovery(uuid, text, text) from public, anon, authenticated;
revoke all on function public.monk_dummy_password_check(text) from public, anon, authenticated;

grant execute on function public.monk_check_rate_limit(text, text, int, int) to service_role;
grant execute on function public.monk_record_login_result(uuid, boolean) to service_role;
grant execute on function public.monk_verify_recovery_only(uuid, text) to service_role;
grant execute on function public.monk_commit_recovery_rotation(uuid, text, text) to service_role;
grant execute on function public.monk_verify_and_rotate_recovery(uuid, text, text) to service_role;
grant execute on function public.monk_dummy_password_check(text) to service_role;
