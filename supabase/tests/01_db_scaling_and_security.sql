-- NekoNap — pgTAP verification suite for scaling, Realtime Broadcast, RLS & security hardening.
-- Run with:
--   supabase test db
-- or against a bootstrapped Postgres 16 database:
--   pg_prove -d <db_url> supabase/tests/01_db_scaling_and_security.sql

begin;

select plan(71);

-- ============================================================================
-- Helper fixtures (rolled back at end of test transaction)
-- ============================================================================
-- Deterministic UUIDs (note: u1 < u2 < u3 < u4 for canonical friendship ordering)
insert into auth.users (id, email) values
    ('00000000-0000-0000-0000-000000000001', 'alice@accounts.monkapp.invalid'),
    ('00000000-0000-0000-0000-000000000002', 'bob@accounts.monkapp.invalid'),
    ('00000000-0000-0000-0000-000000000003', 'carol@accounts.monkapp.invalid'),
    ('00000000-0000-0000-0000-000000000004', 'dave@accounts.monkapp.invalid'),
    ('00000000-0000-0000-0000-000000000005', 'eve@accounts.monkapp.invalid')
on conflict (id) do nothing;

-- Profiles: alice(1), bob(2 accepted friend of alice), carol(3 pending incoming to alice),
-- dave(4 pending outgoing from alice), eve(5 stranger/blocked)
insert into public.profiles (
    id, username, display_name, friend_code, auto_accept_friends, share_platform_breakdown,
    monk_mood, daily_limit, current_streak, today_reels, today_date
) values
    ('00000000-0000-0000-0000-000000000001', 'alice', 'Alice', 'ALICE111', true,  true,  'HEALTHY', 20, 5, 3, current_date),
    ('00000000-0000-0000-0000-000000000002', 'bob',   'Bob',   'BOBBB222', true,  true,  'WORRIED', 15, 2, 7, current_date),
    ('00000000-0000-0000-0000-000000000003', 'carol', 'Carol', 'CAROL333', true,  false, 'TIRED',   12, 9, 4, current_date),
    ('00000000-0000-0000-0000-000000000004', 'dave',  'Dave',  'DAVEE444', false, false, 'DROOPY',  10, 1, 8, current_date),
    ('00000000-0000-0000-0000-000000000005', 'eve',   'Eve',   'EVEEE555', false, false, 'HEALTHY', 10, 0, 0, current_date);

select public.monk_create_account_creds(
    '00000000-0000-0000-0000-000000000001'::uuid,
    'alice',
    'alice@accounts.monkapp.invalid',
    'MONK-AAAA-BBBB-CCCC'
);

-- Pre-seed historical stats for alice (including 40d-old row for pruning test)
insert into public.daily_stats_sync (
    user_id, stat_date, total_reels, daily_limit, ig_reels, yt_reels, fb_reels, snap_reels, tiktok_reels
) values
    ('00000000-0000-0000-0000-000000000001', current_date - 40, 10, 20, 4, 3, 1, 1, 1),
    ('00000000-0000-0000-0000-000000000001', current_date - 35, 11, 20, 5, 3, 1, 1, 1),
    ('00000000-0000-0000-0000-000000000001', current_date - 3,   6, 20, 2, 2, 1, 0, 1),
    ('00000000-0000-0000-0000-000000000002', current_date - 1,   7, 15, 3, 2, 1, 1, 0);

-- Clear seed broadcasts before testing triggers
delete from realtime.messages;

-- ============================================================================
-- 1. Publication, indexes, function hardening, InitPlan RLS checks
-- ============================================================================

select is(
    (
        select count(*)::int
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename in ('friendships', 'profiles', 'daily_stats_sync')
    ),
    0,
    'friendships, profiles, and daily_stats_sync are removed from supabase_realtime publication'
);

select is(
    (
        select count(*)::int
        from pg_indexes
        where schemaname = 'public'
          and indexname in ('idx_profiles_username_lower', 'idx_profiles_friend_code')
    ),
    0,
    'redundant UNIQUE-duplicate indexes idx_profiles_username_lower and idx_profiles_friend_code are dropped'
);

select ok(
    exists (
        select 1 from pg_indexes
        where schemaname = 'public'
          and tablename = 'daily_stats_sync'
          and indexname = 'idx_daily_stats_stat_date'
    ),
    'retention pruning index idx_daily_stats_stat_date exists'
);

select is(
    (
        select count(*)::int
        from pg_proc p
        join pg_namespace n on n.oid = p.pronamespace
        where n.nspname = 'public'
          and p.proname in (
              'guard_profile_immutable_fields',
              'touch_updated_at',
              'is_accepted_friend',
              'has_friend_relationship',
              'wipe_platform_breakdown_on_opt_out',
              'prune_old_daily_stats',
              'broadcast_friendship_changes',
              'broadcast_profile_changes',
              'broadcast_daily_stats_changes',
              'sync_today_stats',
              'get_friends_dashboard'
          )
          and 'search_path=public, private, pg_temp' = any(coalesce(p.proconfig, array[]::text[]))
    ),
    11,
    'all 11 created/updated SQL functions pin search_path = public, private, pg_temp'
);

select ok(
    not exists (
        select 1
        from pg_policies
        where (
            (schemaname = 'public' and tablename in ('profiles', 'friendships', 'daily_stats_sync'))
            or (schemaname = 'realtime' and tablename = 'messages')
        )
        and (
            coalesce(qual, '') ~* '(?<!select )auth\.uid\(\)'
            or coalesce(with_check, '') ~* '(?<!select )auth\.uid\(\)'
        )
    ),
    'all RLS policies wrap auth.uid() in (select auth.uid()) for InitPlan caching'
);

-- Privilege checks for RPCs
select ok(
    not has_function_privilege(
        'anon',
        'public.sync_today_stats(date,int,int,int,text,boolean,int,int,int,int,int)',
        'execute'
    ),
    'anon cannot execute sync_today_stats'
);
select ok(
    has_function_privilege(
        'authenticated',
        'public.sync_today_stats(date,int,int,int,text,boolean,int,int,int,int,int)',
        'execute'
    ),
    'authenticated can execute sync_today_stats'
);
select ok(
    not has_function_privilege('anon', 'public.get_friends_dashboard(date)', 'execute'),
    'anon cannot execute get_friends_dashboard'
);
select ok(
    has_function_privilege('authenticated', 'public.get_friends_dashboard(date)', 'execute'),
    'authenticated can execute get_friends_dashboard'
);
select ok(
    not has_function_privilege('authenticated', 'public.prune_old_daily_stats()', 'execute'),
    'authenticated cannot execute prune_old_daily_stats'
);
select ok(
    not has_function_privilege('anon', 'public.prune_old_daily_stats()', 'execute'),
    'anon cannot execute prune_old_daily_stats'
);

-- ============================================================================
-- 2. Realtime Broadcast triggers (scoped topics, privacy, block masking)
-- ============================================================================

-- Pending incoming request carol(3) -> alice(1): notifies BOTH participants only
insert into public.friendships (user_a, user_b, requester_id, status)
values ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000003', 'pending');

select is(
    (select array_agg(topic order by topic) from realtime.messages),
    array['user:00000000-0000-0000-0000-000000000001:friends', 'user:00000000-0000-0000-0000-000000000003:friends'],
    'pending friendship INSERT broadcasts only to user_a and user_b topics'
);
delete from realtime.messages;

-- Accepted friendship alice(1) <-> bob(2) + pending outgoing alice(1) -> dave(4)
insert into public.friendships (user_a, user_b, requester_id, status) values
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', 'accepted'),
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000001', 'pending');
delete from realtime.messages;

-- Blocked INSERT alice(1) blocks eve(5): notifies ONLY blocker (alice), NOT eve
insert into public.friendships (user_a, user_b, requester_id, status, blocked_by)
values ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000001', 'blocked', '00000000-0000-0000-0000-000000000001');

select is(
    (select array_agg(topic order by topic) from realtime.messages),
    array['user:00000000-0000-0000-0000-000000000001:friends'],
    'blocked friendship INSERT notifies only blocked_by'
);
delete from realtime.messages;

-- Blocked DELETE (unblock) notifies ONLY blocker (alice), NOT eve
delete from public.friendships
where user_a = '00000000-0000-0000-0000-000000000001'
  and user_b = '00000000-0000-0000-0000-000000000005';

select is(
    (select array_agg(topic order by topic) from realtime.messages),
    array['user:00000000-0000-0000-0000-000000000001:friends'],
    'blocked friendship DELETE notifies only blocked_by'
);
delete from realtime.messages;

-- Pending -> Blocked UPDATE masks event as DELETE with null blocked_by to counterparty
insert into public.friendships (user_a, user_b, requester_id, status)
values ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000005', 'pending');
delete from realtime.messages;

update public.friendships
set status = 'blocked', blocked_by = '00000000-0000-0000-0000-000000000001', requester_id = '00000000-0000-0000-0000-000000000001'
where user_a = '00000000-0000-0000-0000-000000000001'
  and user_b = '00000000-0000-0000-0000-000000000005';

select is(
    (select event from realtime.messages where topic = 'user:00000000-0000-0000-0000-000000000005:friends'),
    'DELETE',
    'pending-to-blocked UPDATE emits masked DELETE event to counterparty'
);
select is(
    (select payload->'old_record'->>'blocked_by' from realtime.messages where topic = 'user:00000000-0000-0000-0000-000000000005:friends'),
    null,
    'masked DELETE to blocked counterparty does not expose blocked_by'
);
select is(
    (select event from realtime.messages where topic = 'user:00000000-0000-0000-0000-000000000001:friends'),
    'UPDATE',
    'pending-to-blocked UPDATE emits UPDATE event to blocker'
);
delete from realtime.messages;

-- Profile change: private-only edit (friend_code / auto_accept_friends) emits 0 broadcasts
update public.profiles
set friend_code = 'ALICE999', auto_accept_friends = false
where id = '00000000-0000-0000-0000-000000000001';

select is(
    (select count(*)::int from realtime.messages),
    0,
    'updating friend_code or auto_accept_friends emits zero broadcasts'
);

-- Profile change: visible field notifies ONLY accepted friend bob(2), NOT pending/blocked/self
update public.profiles
set today_reels = 6
where id = '00000000-0000-0000-0000-000000000001';

select is(
    (select array_agg(topic order by topic) from realtime.messages),
    array['user:00000000-0000-0000-0000-000000000002:friends'],
    'profiles UPDATE broadcasts only to accepted friends (not pending, blocked, or self)'
);
select ok(
    (
        select not (coalesce(payload->'record', '{}'::jsonb) ? 'friend_code')
           and not (coalesce(payload->'record', '{}'::jsonb) ? 'auto_accept_friends')
        from realtime.messages
        limit 1
    ),
    'profiles broadcast payload strips friend_code and auto_accept_friends'
);
delete from realtime.messages;

-- Daily stats change inside 7-day window broadcasts ONLY to accepted friend bob(2)
insert into public.daily_stats_sync (user_id, stat_date, total_reels, daily_limit)
values ('00000000-0000-0000-0000-000000000001', current_date - 1, 9, 20);

select is(
    (select array_agg(topic order by topic) from realtime.messages),
    array['user:00000000-0000-0000-0000-000000000002:friends'],
    'daily_stats_sync INSERT inside active window broadcasts only to accepted friends'
);
delete from realtime.messages;

-- Pruning old (>35d) daily_stats_sync emits 0 broadcasts and keeps <=35d rows
select is(public.prune_old_daily_stats(), 1::bigint, 'prune_old_daily_stats deletes only rows older than 35 days');
select is((select count(*)::int from realtime.messages), 0, 'pruning >35d rows emits zero Realtime broadcasts');
select ok(
    exists (
        select 1 from public.daily_stats_sync
        where user_id = '00000000-0000-0000-0000-000000000001'
          and stat_date = current_date - 35
    ),
    'prune_old_daily_stats retains row at exactly 35 days old'
);

-- ============================================================================
-- 3. realtime.messages RLS policy (user:<auth.uid()>:friends only)
-- ============================================================================

insert into realtime.messages (topic, extension, event, payload, private) values
    ('user:00000000-0000-0000-0000-000000000001:friends', 'broadcast', 'TEST_A', '{}'::jsonb, true),
    ('user:00000000-0000-0000-0000-000000000001:friends', 'presence',  'TEST_P', '{}'::jsonb, true),
    ('user:00000000-0000-0000-0000-000000000002:friends', 'broadcast', 'TEST_B', '{}'::jsonb, true);

set local role authenticated;
select set_config('request.jwt.claims', '{"sub":"00000000-0000-0000-0000-000000000001","role":"authenticated"}', true);
select set_config('realtime.topic', 'user:00000000-0000-0000-0000-000000000001:friends', true);

select is(
    (select count(*)::int from realtime.messages where topic = 'user:00000000-0000-0000-0000-000000000001:friends'),
    1,
    'authenticated user can SELECT only broadcast messages on their own topic'
);
select is(
    (select count(*)::int from realtime.messages where topic = 'user:00000000-0000-0000-0000-000000000002:friends'),
    0,
    'authenticated user cannot SELECT another user topic'
);

select set_config('realtime.topic', 'user:00000000-0000-0000-0000-000000000002:friends', true);
select is(
    (select count(*)::int from realtime.messages where topic = 'user:00000000-0000-0000-0000-000000000002:friends'),
    0,
    'authenticated user cannot bypass RLS by spoofing realtime.topic to another user'
);

select throws_ok(
    $$insert into realtime.messages (topic, extension, event, payload, private)
      values ('user:00000000-0000-0000-0000-000000000001:friends', 'broadcast', 'SPOOF', '{}'::jsonb, true)$$,
    '42501',
    null,
    'authenticated user cannot INSERT spoofed broadcast messages'
);

reset role;
delete from realtime.messages;

-- ============================================================================
-- 4. Requirement (d): get_friends_dashboard hides friend_code & auto_accept_friends
-- ============================================================================

set local role authenticated;
select set_config('request.jwt.claims', '{"sub":"00000000-0000-0000-0000-000000000001","role":"authenticated"}', true);

-- Save dashboard JSON in a transaction-local GUC for concise assertions
select set_config('test.dashboard', public.get_friends_dashboard(current_date - 6)::text, true);

select is(
    (current_setting('test.dashboard')::jsonb->'my_profile'->>'friend_code'),
    'ALICE999',
    'get_friends_dashboard returns friend_code for my_profile'
);
select is(
    (current_setting('test.dashboard')::jsonb->'my_profile'->>'auto_accept_friends')::boolean,
    false,
    'get_friends_dashboard returns auto_accept_friends for my_profile'
);
select is(
    jsonb_array_length(current_setting('test.dashboard')::jsonb->'accepted_friends'),
    1,
    'get_friends_dashboard returns 1 accepted friend'
);
select ok(
    not ((current_setting('test.dashboard')::jsonb->'accepted_friends'->0) ? 'friend_code')
    and not ((current_setting('test.dashboard')::jsonb->'accepted_friends'->0) ? 'auto_accept_friends'),
    'get_friends_dashboard omits friend_code and auto_accept_friends from accepted_friends'
);
select is(
    jsonb_array_length(current_setting('test.dashboard')::jsonb->'accepted_friends'->0->'week_history'),
    1,
    'get_friends_dashboard includes 7-day week_history for accepted friends'
);
select is(
    jsonb_array_length(current_setting('test.dashboard')::jsonb->'incoming_requests'),
    1,
    'get_friends_dashboard returns 1 incoming pending request'
);
select ok(
    not ((current_setting('test.dashboard')::jsonb->'incoming_requests'->0) ? 'friend_code')
    and not ((current_setting('test.dashboard')::jsonb->'incoming_requests'->0) ? 'auto_accept_friends')
    and not ((current_setting('test.dashboard')::jsonb->'incoming_requests'->0) ? 'today_reels'),
    'get_friends_dashboard hides friend_code, auto_accept_friends, and stats from incoming pending requesters'
);
select is(
    jsonb_array_length(current_setting('test.dashboard')::jsonb->'outgoing_requests'),
    1,
    'get_friends_dashboard returns 1 outgoing pending request'
);
select ok(
    not ((current_setting('test.dashboard')::jsonb->'outgoing_requests'->0) ? 'friend_code')
    and not ((current_setting('test.dashboard')::jsonb->'outgoing_requests'->0) ? 'auto_accept_friends')
    and not ((current_setting('test.dashboard')::jsonb->'outgoing_requests'->0) ? 'today_reels'),
    'get_friends_dashboard hides friend_code, auto_accept_friends, and stats from outgoing pending requests'
);

-- ============================================================================
-- 5. Requirement (e): sync_today_stats validation, single-row upsert & wipe
-- ============================================================================

select throws_ok(
    $$select public.sync_today_stats(current_date - 2, 5, 20, 1, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects backdated stat_date (current_date - 2)'
);
select throws_ok(
    $$select public.sync_today_stats(current_date + 2, 5, 20, 1, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects future stat_date (current_date + 2)'
);
select throws_ok(
    $$select public.sync_today_stats(null, 5, 20, 1, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects null stat_date'
);
select throws_ok(
    $$select public.sync_today_stats(current_date, 5001, 20, 1, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects total_reels > 5000'
);
select throws_ok(
    $$select public.sync_today_stats(current_date, -1, 20, 1, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects negative total_reels'
);
select throws_ok(
    $$select public.sync_today_stats(current_date, 5, 0, 1, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects daily_limit < 1'
);
select throws_ok(
    $$select public.sync_today_stats(current_date, 5, 20, 3651, 'HEALTHY', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects current_streak > 3650'
);
select throws_ok(
    $$select public.sync_today_stats(current_date, 5, 20, 1, 'INVALID_MOOD', false, null, null, null, null, null)$$,
    '22023',
    null,
    'sync_today_stats rejects invalid monk_mood enum'
);
select throws_ok(
    $$select public.sync_today_stats(current_date, 5, 20, 1, 'HEALTHY', true, 5001, 0, 0, 0, 0)$$,
    '22023',
    null,
    'sync_today_stats rejects out-of-range platform count when sharing enabled'
);

-- Valid sync with share_platform_breakdown = true
select is(
    (public.sync_today_stats(current_date, 12, 25, 6, 'WORRIED', true, 5, 4, 1, 1, 1)->>'ok')::boolean,
    true,
    'sync_today_stats succeeds with valid inputs and sharing enabled'
);

-- Late flush of yesterday does NOT regress today's profile counters
select is(
    (public.sync_today_stats(current_date - 1, 99, 50, 1, 'ROTTED', true, 10, 10, 0, 0, 0)->>'ok')::boolean,
    true,
    'sync_today_stats accepts current_date - 1 for late flush'
);
reset role;
select is(
    (select today_reels from public.profiles where id = '00000000-0000-0000-0000-000000000001'),
    12,
    'late flush of yesterday does not overwrite today_reels on profiles'
);

-- Now call sync_today_stats with p_share_breakdown = false (even with stale non-null args):
-- must NULL platform columns on BOTH today's row AND ALL existing historical rows!
set local role authenticated;
select set_config('request.jwt.claims', '{"sub":"00000000-0000-0000-0000-000000000001","role":"authenticated"}', true);

select is(
    (public.sync_today_stats(current_date, 13, 25, 6, 'WORRIED', false, 9, 9, 9, 9, 9)->>'wiped_rows')::int,
    4,
    'sync_today_stats(share=false) wipes all 4 historical/existing rows with non-null breakdowns'
);
reset role;

select is(
    (
        select count(*)::int
        from public.daily_stats_sync
        where user_id = '00000000-0000-0000-0000-000000000001'
          and (
              ig_reels is not null
              or yt_reels is not null
              or fb_reels is not null
              or snap_reels is not null
              or tiktok_reels is not null
          )
    ),
    0,
    'no daily_stats_sync rows retain platform breakdowns after p_share_breakdown = false'
);
select is(
    (select share_platform_breakdown from public.profiles where id = '00000000-0000-0000-0000-000000000001'),
    false,
    'profiles.share_platform_breakdown updated to false'
);

-- Read-time defense-in-depth in get_friends_dashboard: even if bob's row has platform counts,
-- flipping bob's share_platform_breakdown off clears them and hides them from alice.
update public.profiles set share_platform_breakdown = false where id = '00000000-0000-0000-0000-000000000002';
select is(
    (
        select ig_reels from public.daily_stats_sync
        where user_id = '00000000-0000-0000-0000-000000000002'
          and stat_date = current_date - 1
    ),
    null::int,
    'direct profile UPDATE setting share_platform_breakdown = false wipes historical platform breakdowns'
);

-- ============================================================================
-- 6. Direct table privilege & RLS lockdown
-- ============================================================================

set local role authenticated;
select set_config('request.jwt.claims', '{"sub":"00000000-0000-0000-0000-000000000001","role":"authenticated"}', true);

select lives_ok(
    $$update public.profiles set display_name = 'Alice Updated', auto_accept_friends = true where id = '00000000-0000-0000-0000-000000000001'$$,
    'authenticated can directly update safe preference columns on own profile'
);
select throws_ok(
    $$update public.profiles set today_reels = 0 where id = '00000000-0000-0000-0000-000000000001'$$,
    '42501',
    null,
    'authenticated cannot directly update today_reels on profiles'
);
select throws_ok(
    $$update public.profiles set current_streak = 999 where id = '00000000-0000-0000-0000-000000000001'$$,
    '42501',
    null,
    'authenticated cannot directly update current_streak on profiles'
);
select throws_ok(
    $$update public.profiles set friend_code = 'HACKED99' where id = '00000000-0000-0000-0000-000000000001'$$,
    '42501',
    null,
    'authenticated cannot directly update friend_code on profiles'
);
select throws_ok(
    $$insert into public.daily_stats_sync (user_id, stat_date, total_reels, daily_limit)
      values ('00000000-0000-0000-0000-000000000001', current_date + 5, 1, 10)$$,
    '42501',
    null,
    'direct daily_stats_sync INSERT rejects future stat_date outside +/-1 day'
);
select throws_ok(
    $$insert into public.daily_stats_sync (user_id, stat_date, total_reels, daily_limit, ig_reels)
      values ('00000000-0000-0000-0000-000000000001', current_date + 1, 5, 10, 3)$$,
    '42501',
    null,
    'direct daily_stats_sync INSERT rejects non-null ig_reels when share_platform_breakdown = false'
);

reset role;

-- ============================================================================
-- 7. Requirement (b): monk_verify_recovery_only preserves recovery key
-- ============================================================================

select is(
    public.monk_verify_recovery_only('00000000-0000-0000-0000-000000000001'::uuid, 'MONK-AAAA-BBBB-CCCC'),
    true,
    'monk_verify_recovery_only succeeds with valid recovery key'
);
select is(
    public.monk_verify_recovery_only('00000000-0000-0000-0000-000000000001'::uuid, 'MONK-AAAA-BBBB-CCCC'),
    true,
    'recovery key remains intact after phase-1 verify without rotation (simulated password update failure)'
);
select is(
    public.monk_commit_recovery_rotation(
        '00000000-0000-0000-0000-000000000001'::uuid,
        'MONK-AAAA-BBBB-CCCC',
        'MONK-DDDD-EEEE-FFFF'
    ),
    true,
    'monk_commit_recovery_rotation succeeds once password update completes'
);
select is(
    public.monk_verify_recovery_only('00000000-0000-0000-0000-000000000001'::uuid, 'MONK-AAAA-BBBB-CCCC'),
    false,
    'old recovery key is invalid after successful CAS rotation'
);
select is(
    public.monk_verify_recovery_only('00000000-0000-0000-0000-000000000001'::uuid, 'MONK-DDDD-EEEE-FFFF'),
    true,
    'new recovery key is active after successful CAS rotation'
);

-- ============================================================================
-- 8. Requirement (c): expired lockout resets failure counters cleanly
-- ============================================================================

-- Login lockout: 8 failures -> locked, expire lockout, 1 failure -> failed_logins = 1 & unlocked
do $$
begin
    for i in 1..8 loop
        perform public.monk_record_login_result('00000000-0000-0000-0000-000000000001'::uuid, false);
    end loop;
end $$;

select ok(
    (select failed_logins = 8 and login_locked_until > now()
     from private.account_credentials
     where user_id = '00000000-0000-0000-0000-000000000001'),
    '8 failed logins trigger login lockout'
);

update private.account_credentials
set login_locked_until = now() - interval '1 second'
where user_id = '00000000-0000-0000-0000-000000000001';

select public.monk_record_login_result('00000000-0000-0000-0000-000000000001'::uuid, false);

select ok(
    (select failed_logins = 1 and login_locked_until is null
     from private.account_credentials
     where user_id = '00000000-0000-0000-0000-000000000001'),
    'expired login lockout resets failed_logins to 1 and clears lock instead of immediately re-locking'
);

-- Reset lockout (monk_verify_recovery_only): 5 failures -> locked, expire, 1 failure -> failed_resets = 1 & unlocked
do $$
begin
    for i in 1..5 loop
        perform public.monk_verify_recovery_only('00000000-0000-0000-0000-000000000001'::uuid, 'MONK-WRNG-WRNG-WRNG');
    end loop;
end $$;

select ok(
    (select failed_resets = 5 and reset_locked_until > now()
     from private.account_credentials
     where user_id = '00000000-0000-0000-0000-000000000001'),
    '5 failed recovery verifies trigger reset lockout'
);

update private.account_credentials
set reset_locked_until = now() - interval '1 second'
where user_id = '00000000-0000-0000-0000-000000000001';

select is(
    public.monk_verify_recovery_only('00000000-0000-0000-0000-000000000001'::uuid, 'MONK-WRNG-WRNG-WRNG'),
    false,
    'wrong key after expired reset lockout returns false'
);
select ok(
    (select failed_resets = 1 and reset_locked_until is null
     from private.account_credentials
     where user_id = '00000000-0000-0000-0000-000000000001'),
    'expired reset lockout resets failed_resets to 1 and clears lock in monk_verify_recovery_only'
);

-- Legacy monk_verify_and_rotate_recovery expired lockout reset
update private.account_credentials
set failed_resets = 5, reset_locked_until = now() - interval '1 second'
where user_id = '00000000-0000-0000-0000-000000000001';

select is(
    public.monk_verify_and_rotate_recovery(
        '00000000-0000-0000-0000-000000000001'::uuid,
        'MONK-WRNG-WRNG-WRNG',
        'MONK-NEXT-NEXT-NEXT'
    ),
    false,
    'legacy monk_verify_and_rotate_recovery rejects wrong key after expired lockout'
);
select ok(
    (select failed_resets = 1 and reset_locked_until is null
     from private.account_credentials
     where user_id = '00000000-0000-0000-0000-000000000001'),
    'expired reset lockout resets failed_resets to 1 and clears lock in legacy monk_verify_and_rotate_recovery'
);

select * from finish();
rollback;
