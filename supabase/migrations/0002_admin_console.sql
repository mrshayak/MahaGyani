-- =============================================================================
-- MahaGyani Admin Web Console
-- Migration: 0002_admin_console.sql
--
-- Security Design:
--   - RLS enabled on EVERY table in public schema.
--   - Zero auth.role(), zero user_metadata checks. Admin access checks
--     public.admin_roles (user_id = auth.uid()).
--   - Admin PIN is stored ONLY as a bcrypt hash via pgcrypto (crypt/gen_salt).
--   - Default initial PIN hash is for '2026' — change immediately via Settings.
--   - Zero dummy/mock student, test, or squad rows are inserted.
-- =============================================================================

create extension if not exists pgcrypto with schema extensions;

-- -----------------------------------------------------------------------------
-- 1. admin_roles — Explicit RBAC allow-list for Supabase Auth Admin accounts
-- -----------------------------------------------------------------------------
create table if not exists public.admin_roles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  role text not null check (role in ('founder', 'admin', 'moderator')),
  display_name text not null default 'Admin',
  created_at timestamptz not null default now()
);

alter table public.admin_roles enable row level security;
revoke all on public.admin_roles from anon;
grant select on public.admin_roles to authenticated;
grant all on public.admin_roles to service_role;

drop policy if exists "Users can read own admin role" on public.admin_roles;
create policy "Users can read own admin role"
  on public.admin_roles
  for select
  to authenticated
  using ((select auth.uid()) = user_id);

-- Helper function (SECURITY INVOKER — safe under caller's RLS)
create or replace function public.is_admin_user()
returns boolean
language sql
stable
security invoker
set search_path = public, pg_temp
as $$
  select exists (
    select 1 from public.admin_roles
     where user_id = (select auth.uid())
       and role in ('founder', 'admin', 'moderator')
  );
$$;

grant execute on function public.is_admin_user() to authenticated;

-- -----------------------------------------------------------------------------
-- 2. admin_config — Singleton global settings + bcrypt-hashed Founder PIN
-- -----------------------------------------------------------------------------
create table if not exists public.admin_config (
  id integer primary key default 1 check (id = 1),
  pin_hash text not null,
  exam_countdown_date date not null default '2027-02-01',
  duplicate_merge_threshold integer not null default 88 check (duplicate_merge_threshold between 60 and 99),
  bilingual_default text not null default 'en' check (bilingual_default in ('en', 'hi')),
  maintenance_mode boolean not null default false,
  first_attempt_anticheat boolean not null default true,
  failed_pin_attempts integer not null default 0 check (failed_pin_attempts >= 0),
  locked_until timestamptz,
  app_version text not null default 'v1.0.0',
  updated_at timestamptz not null default now()
);

-- Initialize singleton row with bcrypt-hashed default PIN ('2026') — change immediately after login!
insert into public.admin_config (id, pin_hash)
values (1, extensions.crypt('2026', extensions.gen_salt('bf', 10)))
on conflict (id) do nothing;

alter table public.admin_config enable row level security;
revoke all on public.admin_config from anon, authenticated;
grant select, update on public.admin_config to authenticated;
grant all on public.admin_config to service_role;

drop policy if exists "Admins read config" on public.admin_config;
create policy "Admins read config"
  on public.admin_config
  for select
  to authenticated
  using (public.is_admin_user());

drop policy if exists "Admins update config" on public.admin_config;
create policy "Admins update config"
  on public.admin_config
  for update
  to authenticated
  using (public.is_admin_user())
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 3. students — Student directory & creator verification / ban flags
-- -----------------------------------------------------------------------------
create table if not exists public.students (
  id text primary key check (char_length(id) between 1 and 128),
  display_name text not null,
  email text,
  board text not null default 'BSEB',
  class_level text not null default 'Class 12',
  medium text not null default 'hi' check (medium in ('en', 'hi', 'both')),
  streak_days integer not null default 0 check (streak_days >= 0),
  published_tests_count integer not null default 0 check (published_tests_count >= 0),
  weekly_points numeric(10, 2) not null default 0,
  is_verified_creator boolean not null default false,
  is_flagged boolean not null default false,
  is_banned boolean not null default false,
  avatar_url text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_students_board on public.students (board);
create index if not exists idx_students_weekly_pts on public.students (weekly_points desc);

alter table public.students enable row level security;
revoke all on public.students from anon;
grant select, insert, update, delete on public.students to authenticated;
grant all on public.students to service_role;

drop policy if exists "Admins manage students" on public.students;
create policy "Admins manage students"
  on public.students
  for all
  to authenticated
  using (public.is_admin_user())
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 4. cached_tests — Canonical YouTube / PDF Mahamarathon tests & moderation
-- -----------------------------------------------------------------------------
create table if not exists public.cached_tests (
  id uuid primary key default gen_random_uuid(),
  video_id text unique,
  source_url text,
  title text not null check (char_length(title) between 2 and 240),
  board text not null default 'BSEB',
  class_level text not null default 'Class 12',
  subject text not null default 'Physics',
  medium text not null default 'hi' check (medium in ('en', 'hi', 'both')),
  creator_id text,
  creator_name text not null default 'Student',
  raw_count integer not null default 0 check (raw_count >= 0),
  unique_count integer not null default 0 check (unique_count >= 0),
  obj_count integer not null default 0 check (obj_count >= 0),
  subj_count integer not null default 0 check (subj_count >= 0),
  duplicates_merged integer not null default 0 check (duplicates_merged >= 0),
  plays_count integer not null default 0 check (plays_count >= 0),
  moderation_status text not null default 'pending' check (moderation_status in ('pending', 'verified', 'removed')),
  is_verified boolean not null default false,
  is_pinned boolean not null default false,
  is_deleted boolean not null default false,
  force_reextract_requested boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_cached_tests_status on public.cached_tests (is_deleted, moderation_status, created_at desc);
create index if not exists idx_cached_tests_plays on public.cached_tests (plays_count desc);

alter table public.cached_tests enable row level security;
revoke all on public.cached_tests from anon;
grant select on public.cached_tests to anon;
grant select, insert, update, delete on public.cached_tests to authenticated;
grant all on public.cached_tests to service_role;

drop policy if exists "Public reads verified tests" on public.cached_tests;
create policy "Public reads verified tests"
  on public.cached_tests
  for select
  to anon
  using (is_verified = true and is_deleted = false);

drop policy if exists "Admins manage cached tests" on public.cached_tests;
create policy "Admins manage cached tests"
  on public.cached_tests
  for all
  to authenticated
  using (public.is_admin_user())
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 5. cached_test_questions — Unlimited questions per cached test
-- -----------------------------------------------------------------------------
create table if not exists public.cached_test_questions (
  id uuid primary key default gen_random_uuid(),
  test_id uuid not null references public.cached_tests(id) on delete cascade,
  order_index integer not null default 0,
  type text not null default 'objective' check (type in ('objective', 'subjective')),
  question_text text not null,
  options jsonb not null default '[]'::jsonb,
  correct_option text not null default '',
  model_answer text not null default '',
  repeat_count integer not null default 1 check (repeat_count >= 1),
  timestamps jsonb not null default '[]'::jsonb,
  updated_at timestamptz not null default now()
);

create index if not exists idx_ctq_test_order on public.cached_test_questions (test_id, order_index);

alter table public.cached_test_questions enable row level security;
revoke all on public.cached_test_questions from anon;
grant select, insert, update, delete on public.cached_test_questions to authenticated;
grant all on public.cached_test_questions to service_role;

drop policy if exists "Admins manage questions" on public.cached_test_questions;
create policy "Admins manage questions"
  on public.cached_test_questions
  for all
  to authenticated
  using (public.is_admin_user())
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 6. squads — Active 4–5 member study squads
-- -----------------------------------------------------------------------------
create table if not exists public.squads (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  invite_code text not null unique check (invite_code ~ '^[A-Z0-9]{6}$'),
  board text not null default 'BSEB 12th',
  member_count integer not null default 1 check (member_count between 0 and 5),
  max_members integer not null default 5 check (max_members in (4, 5)),
  weekly_avg_score numeric(5, 2) not null default 0,
  completion_pct numeric(5, 2) not null default 0,
  weekly_points numeric(10, 2) not null default 0,
  members jsonb not null default '[]'::jsonb,
  is_disbanded boolean not null default false,
  created_at timestamptz not null default now()
);

alter table public.squads enable row level security;
revoke all on public.squads from anon;
grant select, insert, update, delete on public.squads to authenticated;
grant all on public.squads to service_role;

drop policy if exists "Admins manage squads" on public.squads;
create policy "Admins manage squads"
  on public.squads
  for all
  to authenticated
  using (public.is_admin_user())
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 7. weekly_leaderboard_snapshots — Archived Top 10 winners per weekly reset
-- -----------------------------------------------------------------------------
create table if not exists public.weekly_leaderboard_snapshots (
  id uuid primary key default gen_random_uuid(),
  week_label text not null,
  category text not null check (category in ('squad', 'topper', 'creator')),
  winners jsonb not null default '[]'::jsonb,
  reset_by uuid references auth.users(id),
  created_at timestamptz not null default now()
);

alter table public.weekly_leaderboard_snapshots enable row level security;
revoke all on public.weekly_leaderboard_snapshots from anon;
grant select, insert on public.weekly_leaderboard_snapshots to authenticated;
grant all on public.weekly_leaderboard_snapshots to service_role;

drop policy if exists "Admins manage leaderboard snapshots" on public.weekly_leaderboard_snapshots;
create policy "Admins manage leaderboard snapshots"
  on public.weekly_leaderboard_snapshots
  for all
  to authenticated
  using (public.is_admin_user())
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 8. broadcast_alerts — Targeted exam announcements pushed live
-- -----------------------------------------------------------------------------
create table if not exists public.broadcast_alerts (
  id uuid primary key default gen_random_uuid(),
  audience_board text not null default 'ALL',
  title text not null check (char_length(title) between 2 and 120),
  body text not null check (char_length(body) between 2 and 500),
  sent_count integer not null default 0 check (sent_count >= 0),
  created_by uuid references auth.users(id),
  created_at timestamptz not null default now()
);

alter table public.broadcast_alerts enable row level security;
revoke all on public.broadcast_alerts from anon;
grant select on public.broadcast_alerts to anon, authenticated;
grant insert, update, delete on public.broadcast_alerts to authenticated;
grant all on public.broadcast_alerts to service_role;

drop policy if exists "Public reads broadcasts" on public.broadcast_alerts;
create policy "Public reads broadcasts"
  on public.broadcast_alerts
  for select
  to anon, authenticated
  using (true);

drop policy if exists "Admins create broadcasts" on public.broadcast_alerts;
create policy "Admins create broadcasts"
  on public.broadcast_alerts
  for insert
  to authenticated
  with check (public.is_admin_user());

-- -----------------------------------------------------------------------------
-- 9. Secure PIN Verification & Weekly Reset RPCs
--    Note: PIN RPCs use SECURITY DEFINER solely to read/update bcrypt pin_hash
--    with strict 5-try lockout; execute revoked from PUBLIC!
-- -----------------------------------------------------------------------------
create or replace function public.verify_admin_pin(p_pin text)
returns table (ok boolean, locked boolean, attempts_left integer, locked_until timestamptz)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
  v_cfg public.admin_config%rowtype;
  v_max_attempts constant integer := 5;
begin
  select * into v_cfg from public.admin_config where id = 1 for update;
  if not found then
    return query select false, false, 0, null::timestamptz;
    return;
  end if;

  if v_cfg.locked_until is not null and v_cfg.locked_until > now() then
    return query select false, true, 0, v_cfg.locked_until;
    return;
  end if;

  if extensions.crypt(coalesce(p_pin, ''), v_cfg.pin_hash) = v_cfg.pin_hash then
    update public.admin_config
       set failed_pin_attempts = 0, locked_until = null, updated_at = now()
     where id = 1;
    return query select true, false, v_max_attempts, null::timestamptz;
  else
    v_cfg.failed_pin_attempts := v_cfg.failed_pin_attempts + 1;
    if v_cfg.failed_pin_attempts >= v_max_attempts then
      v_cfg.locked_until := now() + interval '15 minutes';
      update public.admin_config
         set failed_pin_attempts = v_cfg.failed_pin_attempts,
             locked_until = v_cfg.locked_until,
             updated_at = now()
       where id = 1;
      return query select false, true, 0, v_cfg.locked_until;
    else
      update public.admin_config
         set failed_pin_attempts = v_cfg.failed_pin_attempts,
             updated_at = now()
       where id = 1;
      return query select false, false, greatest(v_max_attempts - v_cfg.failed_pin_attempts, 0), null::timestamptz;
    end if;
  end if;
end;
$$;

revoke all on function public.verify_admin_pin(text) from public;
grant execute on function public.verify_admin_pin(text) to anon, authenticated, service_role;

create or replace function public.update_admin_pin(p_current_pin text, p_new_pin text)
returns boolean
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
  v_hash text;
begin
  if not public.is_admin_user() then
    raise exception 'Admin role required';
  end if;
  if p_new_pin !~ '^[0-9]{4}$' then
    raise exception 'PIN must be exactly 4 digits';
  end if;

  select pin_hash into v_hash from public.admin_config where id = 1 for update;
  if extensions.crypt(coalesce(p_current_pin, ''), v_hash) <> v_hash then
    return false;
  end if;

  update public.admin_config
     set pin_hash = extensions.crypt(p_new_pin, extensions.gen_salt('bf', 10)),
         failed_pin_attempts = 0,
         locked_until = null,
         updated_at = now()
   where id = 1;
  return true;
end;
$$;

revoke all on function public.update_admin_pin(text, text) from public, anon;
grant execute on function public.update_admin_pin(text, text) to authenticated, service_role;

create or replace function public.reset_weekly_leaderboard(p_week_label text)
returns jsonb
language plpgsql
security invoker
set search_path = public, pg_temp
as $$
declare
  v_squads jsonb;
  v_toppers jsonb;
  v_creators jsonb;
begin
  if not public.is_admin_user() then
    raise exception 'Admin role required';
  end if;

  select coalesce(jsonb_agg(row_to_json(t)), '[]'::jsonb) into v_squads
    from (select id, name, invite_code, board, weekly_avg_score, completion_pct, weekly_points
            from public.squads where is_disbanded = false order by weekly_points desc limit 10) t;

  select coalesce(jsonb_agg(row_to_json(t)), '[]'::jsonb) into v_toppers
    from (select id, display_name, board, class_level, streak_days, weekly_points
            from public.students where is_banned = false order by weekly_points desc limit 10) t;

  select coalesce(jsonb_agg(row_to_json(t)), '[]'::jsonb) into v_creators
    from (select id, display_name, board, published_tests_count, weekly_points
            from public.students where is_banned = false and published_tests_count > 0
            order by published_tests_count desc, weekly_points desc limit 10) t;

  insert into public.weekly_leaderboard_snapshots (week_label, category, winners, reset_by)
  values
    (p_week_label, 'squad', v_squads, (select auth.uid())),
    (p_week_label, 'topper', v_toppers, (select auth.uid())),
    (p_week_label, 'creator', v_creators, (select auth.uid()));

  update public.squads set weekly_points = 0, weekly_avg_score = 0, completion_pct = 0 where is_disbanded = false;
  update public.students set weekly_points = 0;

  return jsonb_build_object('ok', true, 'week', p_week_label, 'squadsArchived', jsonb_array_length(v_squads), 'toppersArchived', jsonb_array_length(v_toppers));
end;
$$;

revoke all on function public.reset_weekly_leaderboard(text) from public, anon;
grant execute on function public.reset_weekly_leaderboard(text) to authenticated, service_role;
