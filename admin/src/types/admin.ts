export type Lang = 'en' | 'hi';

export interface AdminConfig {
  id: number;
  exam_countdown_date: string;
  duplicate_merge_threshold: number;
  bilingual_default: Lang;
  maintenance_mode: boolean;
  first_attempt_anticheat: boolean;
  failed_pin_attempts: number;
  locked_until: string | null;
  app_version: string;
  updated_at: string;
}

export interface StudentRow {
  id: string;
  display_name: string;
  email: string | null;
  board: string;
  class_level: string;
  medium: 'en' | 'hi' | 'both';
  streak_days: number;
  published_tests_count: number;
  weekly_points: number;
  is_verified_creator: boolean;
  is_flagged: boolean;
  is_banned: boolean;
  avatar_url: string | null;
  created_at: string;
}

export interface CachedTestRow {
  id: string;
  video_id: string | null;
  source_url: string | null;
  title: string;
  board: string;
  class_level: string;
  subject: string;
  medium: 'en' | 'hi' | 'both';
  creator_id: string | null;
  creator_name: string;
  raw_count: number;
  unique_count: number;
  obj_count: number;
  subj_count: number;
  duplicates_merged: number;
  plays_count: number;
  moderation_status: 'pending' | 'verified' | 'removed';
  is_verified: boolean;
  is_pinned: boolean;
  is_deleted: boolean;
  force_reextract_requested: boolean;
  created_at: string;
}

export interface QuestionRow {
  id: string;
  test_id: string;
  order_index: number;
  type: 'objective' | 'subjective';
  question_text: string;
  options: string[];
  correct_option: string;
  model_answer: string;
  repeat_count: number;
  timestamps: string[];
  updated_at: string;
}

export interface SquadRow {
  id: string;
  name: string;
  invite_code: string;
  board: string;
  member_count: number;
  max_members: number;
  weekly_avg_score: number;
  completion_pct: number;
  weekly_points: number;
  members: Array<{ id: string; name: string; score?: number }>;
  is_disbanded: boolean;
  created_at: string;
}

export interface BroadcastAlertRow {
  id: string;
  audience_board: string;
  title: string;
  body: string;
  sent_count: number;
  created_at: string;
}

export interface LeaderboardSnapshotRow {
  id: string;
  week_label: string;
  category: 'squad' | 'topper' | 'creator';
  winners: Array<Record<string, unknown>>;
  created_at: string;
}
