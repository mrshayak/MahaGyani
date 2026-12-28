-- =============================================================================
-- MahaGyani (by Lumopus) — Supabase Postgres Production Schema
-- Migration: 0001_initial_schema.sql
-- Purpose:
--   1. Async extraction job queue (resumable 4-12 hr marathon extraction)
--   2. Hindi/English full-text & fuzzy question bank search (BSEB/CBSE/JEE/NEET)
--   3. Daily per-user server AI quota enforcement (atomic, race-free)
--   4. Weak-chapter & subject marathon analytics
--
-- Security Notes:
--   - RLS is enabled on EVERY table in public schema.
--   - Auth is handled by Firebase Auth; Vercel API verifies Firebase ID tokens
--     and performs privileged writes using service_role strictly server-side.
--   - Only published question_bank rows are readable via anon/authenticated.
--   - Quota RPC lives in non-exposed `private` schema (never callable by public).
-- =============================================================================

create extension if not exists pgcrypto;
create extension if not exists pg_trgm;

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

-- -----------------------------------------------------------------------------
-- 1. extraction_jobs — Resumable marathon extraction jobs
-- -----------------------------------------------------------------------------
create table if not exists public.extraction_jobs (
  id uuid primary key default gen_random_uuid(),
  firebase_uid text not null check (char_length(firebase_uid) between 1 and 128),
  youtube_video_id text check (youtube_video_id is null or youtube_video_id ~ '^[A-Za-z0-9_-]{11}$'),
  video_title text not null default '' check (char_length(video_title) <= 240),
  source_type text not null check (source_type in ('youtube', 'pdf', 'text', 'topic')),
  source_urls text[] not null default '{}',
  detected_lang text not null default 'en' check (detected_lang in ('en', 'hi', 'both')),
  board text not null check (char_length(board) between 1 and 60),
  class_level text not null check (char_length(class_level) between 1 and 40),
  subject text not null check (char_length(subject) between 1 and 60),
  medium text not null default 'en' check (medium in ('en', 'hi', 'both')),
  exam_pattern text not null default 'CBSE_12',
  ai_mode text not null default 'server' check (ai_mode in ('server', 'byok')),
  status text not null default 'queued'
    check (status in ('queued', 'fetching_transcript', 'extracting', 'merging', 'completed', 'no_captions', 'failed')),
  total_chunks integer not null default 0 check (total_chunks >= 0),
  completed_chunks integer not null default 0 check (completed_chunks >= 0),
  raw_count integer not null default 0 check (raw_count >= 0),
  unique_count integer not null default 0 check (unique_count >= 0),
  duplicates_merged integer not null default 0 check (duplicates_merged >= 0),
  error_code text,
  error_message text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_extraction_jobs_uid_created
  on public.extraction_jobs (firebase_uid, created_at desc);
create index if not exists idx_extraction_jobs_video_id
  on public.extraction_jobs (youtube_video_id) where youtube_video_id is not null;

alter table public.extraction_jobs enable row level security;
revoke all on public.extraction_jobs from anon, authenticated;
grant select, insert, update, delete on public.extraction_jobs to service_role;

-- -----------------------------------------------------------------------------
-- 2. extraction_job_chunks — Overlapping transcript/PDF windows per job
-- -----------------------------------------------------------------------------
create table if not exists public.extraction_job_chunks (
  id uuid primary key default gen_random_uuid(),
  job_id uuid not null references public.extraction_jobs(id) on delete cascade,
  chunk_index integer not null check (chunk_index >= 0),
  chunk_text text not null,
  status text not null default 'pending' check (status in ('pending', 'processing', 'done', 'failed')),
  extracted_questions jsonb not null default '[]'::jsonb,
  attempts integer not null default 0 check (attempts >= 0),
  last_error text,
  updated_at timestamptz not null default now(),
  unique (job_id, chunk_index)
);

create index if not exists idx_job_chunks_job_status
  on public.extraction_job_chunks (job_id, status, chunk_index);

alter table public.extraction_job_chunks enable row level security;
revoke all on public.extraction_job_chunks from anon, authenticated;
grant select, insert, update, delete on public.extraction_job_chunks to service_role;

-- -----------------------------------------------------------------------------
-- 3. question_bank — Searchable bilingual question repository
-- -----------------------------------------------------------------------------
create table if not exists public.question_bank (
  id uuid primary key default gen_random_uuid(),
  firebase_test_id text not null check (char_length(firebase_test_id) between 1 and 128),
  question_hash text not null,
  board text not null,
  class_level text not null,
  subject text not null,
  chapter text,
  exam_year integer check (exam_year is null or (exam_year between 1990 and 2100)),
  medium text not null default 'en' check (medium in ('en', 'hi', 'both')),
  type text not null check (type in ('objective', 'subjective')),
  question_text text not null check (char_length(question_text) between 4 and 4000),
  options jsonb not null default '[]'::jsonb,
  correct_option text not null default '',
  model_answer text not null default '',
  repeat_count integer not null default 1 check (repeat_count >= 1),
  timestamps jsonb not null default '[]'::jsonb,
  source_urls jsonb not null default '[]'::jsonb,
  is_published boolean not null default false,
  search_vector tsvector generated always as (
    to_tsvector('simple', coalesce(question_text, '') || ' ' || coalesce(subject, '') || ' ' || coalesce(chapter, '') || ' ' || coalesce(board, ''))
  ) stored,
  created_at timestamptz not null default now(),
  unique (firebase_test_id, question_hash)
);

create index if not exists idx_question_bank_search
  on public.question_bank using gin (search_vector);
create index if not exists idx_question_bank_trgm
  on public.question_bank using gin (question_text gin_trgm_ops);
create index if not exists idx_question_bank_filters
  on public.question_bank (board, class_level, subject, is_published);

alter table public.question_bank enable row level security;
revoke all on public.question_bank from anon, authenticated;
grant select on public.question_bank to anon, authenticated;
grant select, insert, update, delete on public.question_bank to service_role;

drop policy if exists "Published questions are readable" on public.question_bank;
create policy "Published questions are readable"
  on public.question_bank
  for select
  to anon, authenticated
  using (is_published = true);

-- -----------------------------------------------------------------------------
-- 4. api_usage_daily — Per-user daily server AI quotas (BYOK bypasses this)
-- -----------------------------------------------------------------------------
create table if not exists public.api_usage_daily (
  firebase_uid text not null check (char_length(firebase_uid) between 1 and 128),
  usage_date date not null default (timezone('Asia/Kolkata', now()))::date,
  server_extractions integer not null default 0 check (server_extractions >= 0),
  server_chunks integer not null default 0 check (server_chunks >= 0),
  server_doubts integer not null default 0 check (server_doubts >= 0),
  updated_at timestamptz not null default now(),
  primary key (firebase_uid, usage_date)
);

alter table public.api_usage_daily enable row level security;
revoke all on public.api_usage_daily from anon, authenticated;
grant select, insert, update, delete on public.api_usage_daily to service_role;

-- -----------------------------------------------------------------------------
-- 5. marathon_analytics — Weak-chapter & subject insights per student
-- -----------------------------------------------------------------------------
create table if not exists public.marathon_analytics (
  id uuid primary key default gen_random_uuid(),
  firebase_uid text not null check (char_length(firebase_uid) between 1 and 128),
  test_id text not null check (char_length(test_id) between 1 and 128),
  board text not null,
  class_level text not null default '',
  subject text not null,
  chapter text,
  accuracy numeric(5, 2) not null check (accuracy >= 0 and accuracy <= 100),
  avg_time_per_q numeric(8, 2) not null default 0 check (avg_time_per_q >= 0),
  correct_count integer not null default 0 check (correct_count >= 0),
  wrong_count integer not null default 0 check (wrong_count >= 0),
  skipped_count integer not null default 0 check (skipped_count >= 0),
  created_at timestamptz not null default now()
);

create index if not exists idx_marathon_analytics_uid_subject
  on public.marathon_analytics (firebase_uid, subject, created_at desc);

alter table public.marathon_analytics enable row level security;
revoke all on public.marathon_analytics from anon, authenticated;
grant select, insert, update, delete on public.marathon_analytics to service_role;

-- -----------------------------------------------------------------------------
-- 6. Atomic Quota Function (service_role ONLY — revoked from PUBLIC/anon/auth)
-- -----------------------------------------------------------------------------
create or replace function public.consume_daily_quota(
  p_uid text,
  p_kind text,
  p_limit integer
)
returns table (allowed boolean, used integer, remaining integer, usage_date date)
language plpgsql
security invoker
set search_path = public, pg_temp
as $$
declare
  v_today date := (timezone('Asia/Kolkata', now()))::date;
  v_current integer;
begin
  if p_kind not in ('extraction', 'chunk', 'doubt') then
    raise exception 'Invalid quota kind: %', p_kind;
  end if;

  insert into public.api_usage_daily (firebase_uid, usage_date)
  values (p_uid, v_today)
  on conflict (firebase_uid, usage_date) do nothing;

  if p_kind = 'extraction' then
    update public.api_usage_daily
       set server_extractions = server_extractions + 1,
           updated_at = now()
     where firebase_uid = p_uid
       and usage_date = v_today
       and server_extractions < p_limit
    returning server_extractions into v_current;

    if not found then
      select server_extractions into v_current
        from public.api_usage_daily
       where firebase_uid = p_uid and usage_date = v_today;
      return query select false, coalesce(v_current, p_limit), 0, v_today;
      return;
    end if;
    return query select true, v_current, greatest(p_limit - v_current, 0), v_today;

  elsif p_kind = 'chunk' then
    update public.api_usage_daily
       set server_chunks = server_chunks + 1,
           updated_at = now()
     where firebase_uid = p_uid
       and usage_date = v_today
       and server_chunks < p_limit
    returning server_chunks into v_current;

    if not found then
      select server_chunks into v_current
        from public.api_usage_daily
       where firebase_uid = p_uid and usage_date = v_today;
      return query select false, coalesce(v_current, p_limit), 0, v_today;
      return;
    end if;
    return query select true, v_current, greatest(p_limit - v_current, 0), v_today;

  else
    update public.api_usage_daily
       set server_doubts = server_doubts + 1,
           updated_at = now()
     where firebase_uid = p_uid
       and usage_date = v_today
       and server_doubts < p_limit
    returning server_doubts into v_current;

    if not found then
      select server_doubts into v_current
        from public.api_usage_daily
       where firebase_uid = p_uid and usage_date = v_today;
      return query select false, coalesce(v_current, p_limit), 0, v_today;
      return;
    end if;
    return query select true, v_current, greatest(p_limit - v_current, 0), v_today;
  end if;
end;
$$;

revoke all on function public.consume_daily_quota(text, text, integer) from public, anon, authenticated;
grant execute on function public.consume_daily_quota(text, text, integer) to service_role;

-- updated_at trigger helper
create or replace function private.touch_updated_at()
returns trigger
language plpgsql
security invoker
set search_path = public, pg_temp
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

drop trigger if exists trg_extraction_jobs_touch on public.extraction_jobs;
create trigger trg_extraction_jobs_touch
  before update on public.extraction_jobs
  for each row execute function private.touch_updated_at();

drop trigger if exists trg_job_chunks_touch on public.extraction_job_chunks;
create trigger trg_job_chunks_touch
  before update on public.extraction_job_chunks
  for each row execute function private.touch_updated_at();
