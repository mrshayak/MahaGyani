import { describe, expect, it, vi } from 'vitest';
import { AuthError, verifyFirebaseToken } from '../src/lib/auth.js';
import { resolveAiMode } from '../src/lib/aiClient.js';
import { QuotaExceededError, checkAndConsumeQuota } from '../src/lib/quota.js';

describe('verifyFirebaseToken', () => {
  it('throws AuthError(401) when Authorization header is missing or malformed', async () => {
    await expect(verifyFirebaseToken(undefined)).rejects.toBeInstanceOf(AuthError);
    await expect(verifyFirebaseToken('Basic abc')).rejects.toBeInstanceOf(AuthError);
  });

  it('sets isAdmin strictly from admin custom claim, never from email string', async () => {
    const verifier = vi.fn(async (token: string) => {
      if (token === 'admin-tok') return { uid: 'u1', email: 'new@example.com', admin: true };
      return { uid: 'u2', email: 'anyone@gmail.com' };
    });

    const admin = await verifyFirebaseToken('Bearer admin-tok', verifier);
    expect(admin.isAdmin).toBe(true);
    expect(admin.uid).toBe('u1');

    const regular = await verifyFirebaseToken('Bearer user-tok', verifier);
    expect(regular.isAdmin).toBe(false);
    expect(regular.uid).toBe('u2');
  });
});

describe('resolveAiMode', () => {
  it('selects byok mode when provider and key headers are supplied', () => {
    const mode = resolveAiMode({ 'x-byok-provider': 'openai', 'x-byok-key': 'sk-test-123' });
    expect(mode.mode).toBe('byok');
    expect(mode.provider).toBe('openai');
    expect(mode.apiKey).toBe('sk-test-123');
  });

  it('falls back to server gemini mode when no BYOK headers are present', () => {
    const mode = resolveAiMode({});
    expect(mode.mode).toBe('server');
    expect(mode.provider).toBe('gemini');
    expect(mode.apiKey).toBeUndefined();
  });
});

describe('checkAndConsumeQuota', () => {
  it('skips server quota entirely in BYOK mode', async () => {
    const rpc = vi.fn();
    const res = await checkAndConsumeQuota('u1', 'extraction', 'byok', { rpc });
    expect(res.allowed).toBe(true);
    expect(rpc).not.toHaveBeenCalled();
  });

  it('throws QuotaExceededError(429) when server quota RPC returns allowed=false', async () => {
    const rpc = vi.fn(async () => ({
      data: [{ allowed: false, used: 5, remaining: 0, usage_date: '2026-12-28' }],
      error: null,
    }));

    await expect(
      checkAndConsumeQuota('u1', 'extraction', 'server', { rpc }, 5),
    ).rejects.toBeInstanceOf(QuotaExceededError);
  });
});
