import type { AiMode } from './types.js';

export type QuotaKind = 'extraction' | 'chunk' | 'doubt';

export interface QuotaResult {
  allowed: boolean;
  used: number;
  remaining: number;
  usageDate?: string;
}

export class QuotaExceededError extends Error {
  public readonly statusCode = 429;
  public readonly code = 'QUOTA_EXCEEDED';

  constructor(kind: QuotaKind, limit: number) {
    super(
      `Daily free server ${kind} limit (${limit}) reached. Add your own BYOK API key in Settings for unlimited extraction.`,
    );
    this.name = 'QuotaExceededError';
  }
}

export interface QuotaRpcClient {
  rpc: (
    fn: string,
    args: Record<string, unknown>,
  ) => PromiseLike<{ data: unknown; error: { message: string } | null }>;
}

export function getDefaultLimit(kind: QuotaKind): number {
  if (kind === 'extraction') return Number(process.env.DAILY_FREE_EXTRACTION_LIMIT || 5);
  if (kind === 'chunk') return Number(process.env.DAILY_FREE_CHUNK_LIMIT || 60);
  return Number(process.env.DAILY_FREE_DOUBT_LIMIT || 30);
}

export async function checkAndConsumeQuota(
  uid: string,
  kind: QuotaKind,
  mode: AiMode,
  supabaseClient: QuotaRpcClient,
  limitOverride?: number,
): Promise<QuotaResult> {
  if (mode === 'byok') {
    return { allowed: true, used: 0, remaining: -1 };
  }

  const limit = limitOverride ?? getDefaultLimit(kind);
  const { data, error } = await supabaseClient.rpc('consume_daily_quota', {
    p_uid: uid,
    p_kind: kind,
    p_limit: limit,
  });

  if (error) {
    throw new Error(`Quota check failed: ${error.message}`);
  }

  const row = Array.isArray(data) ? (data[0] as Record<string, unknown> | undefined) : undefined;
  const allowed = Boolean(row?.allowed);
  const used = Number(row?.used ?? 0);
  const remaining = Number(row?.remaining ?? 0);
  const usageDate = typeof row?.usage_date === 'string' ? row.usage_date : undefined;

  if (!allowed) {
    throw new QuotaExceededError(kind, limit);
  }

  return { allowed, used, remaining, usageDate };
}
