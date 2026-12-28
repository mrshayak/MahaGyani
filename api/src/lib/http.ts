import type { VercelResponse } from '@vercel/node';
import { AuthError } from './auth.js';
import { QuotaExceededError } from './quota.js';
import { NoCaptionsError } from './youtube.js';

export function sendError(res: VercelResponse, err: unknown): void {
  if (err instanceof AuthError) {
    res.status(401).json({ error: err.message, code: 'UNAUTHORIZED' });
    return;
  }
  if (err instanceof QuotaExceededError) {
    res.status(429).json({ error: err.message, code: err.code });
    return;
  }
  if (err instanceof NoCaptionsError) {
    res.status(422).json({ error: err.message, code: err.code });
    return;
  }
  const message = err instanceof Error ? err.message : 'Internal server error';
  res.status(500).json({ error: message, code: 'INTERNAL_ERROR' });
}
