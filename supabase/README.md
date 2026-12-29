# NekoNap — Supabase Free Tier Setup Guide ($0/mo)

Everything required to power **Friends** (username + password accounts with zero email/OAuth, one-time recovery keys, friend codes, and derived daily count sync) lives in this folder.

## 1. Create Your Free Supabase Project
1. Go to [supabase.com](https://supabase.com/) → **Start your project** (no credit card required).
2. Create a project named `nekonap` (pick the closest region, e.g., Mumbai `ap-south-1`).
3. Once ready, open **Authentication → Sign In / Providers → Email**:
   - Keep **Email** enabled (used internally with random `<uuid>@accounts.monkapp.invalid` synthetic addresses hidden from users).
   - **Turn OFF "Confirm email"** so instant username-only signups work without sending emails.

## 2. Run the SQL Migrations (in order)
1. Open **SQL Editor → New Query** (or run `supabase db push`).
2. Apply all three migrations in timestamp order:
   - [`migrations/20261224000000_friends_init.sql`](./migrations/20261224000000_friends_init.sql)
   - [`migrations/20261229055500_security_hardening.sql`](./migrations/20261229055500_security_hardening.sql)
   - [`migrations/20261229063000_realtime_and_rpc_scaling.sql`](./migrations/20261229063000_realtime_and_rpc_scaling.sql)
   - Migration 3 replaces unfiltered `postgres_changes` with **private user-scoped Realtime Broadcast topics (`user:<uid>:friends`)**, adds **`sync_today_stats`** and **`get_friends_dashboard`** RPCs (eliminating multi-query polling), locks down direct `profiles` updates to preference columns (`display_name`, `auto_accept_friends`, `share_platform_breakdown`), wraps `auth.uid()` in `(select auth.uid())`, drops redundant `UNIQUE`-duplicate indexes, and adds 35-day retention (`prune_old_daily_stats()`).
   - Once all clients migrate to `get_friends_dashboard`, optionally run a follow-up migration to `REVOKE SELECT (friend_code, auto_accept_friends) ON public.profiles FROM authenticated;`.
   - In **Project Settings → Realtime**, disable **Allow public access to channels** once clients subscribe with `private: true`.

## 3. Deploy the Edge Functions
Using the Supabase CLI on your computer:

```bash
npm install -g supabase
supabase login
supabase link --project-ref YOUR_PROJECT_REF
supabase functions deploy auth-check-username auth-register auth-login auth-reset-password auth-delete friend-invite friend-action friend-rotate-code
```

## 4. Run Automated Server Tests
```bash
# Database pgTAP suite (via local Supabase CLI)
supabase test db

# Or directly against a bootstrapped Postgres 16 DB with pgTAP installed
pg_prove -v -d "$DATABASE_URL" supabase/tests/01_db_scaling_and_security.sql

# Edge Function handler tests (Deno)
deno test --allow-env --allow-net --allow-read supabase/tests/edge_functions_test.ts
```

*(All functions read `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `SUPABASE_SERVICE_ROLE_KEY` automatically inside Supabase Edge Runtime. Never put `service_role` in the Android app!)*

## 5. Connect the Android App & GitHub Releases
1. In Supabase Dashboard → **Project Settings → API Keys**, copy:
   - **Project URL** (`https://<ref>.supabase.co`)
   - **Anon / Publishable Key** (safe to embed in the app)
2. Locally, add both lines to your untracked `local.properties` (see `../local.properties.example`):
   ```properties
   SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
   SUPABASE_ANON_KEY=YOUR_SUPABASE_ANON_KEY
   ```
3. On GitHub (`BishakD/NekoNap` → **Settings → Secrets and variables → Actions**), add repository secrets:
   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY`
4. Push a release tag (e.g., `v4.9`) to build `NekoNap_v4.9.apk` via `.github/workflows/release.yml` — the Friends tab lights up automatically!

## Important Free-Tier Notes
- **7-day inactivity pause:** Supabase pauses Free projects after 1 week with very low DB activity (you receive a warning email first, and can click **Resume** anytime within 1 year with zero data loss).
- **No billing surprises:** No card is attached; exceeding free quotas throttles requests instead of charging you.
