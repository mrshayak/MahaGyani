import type { VercelRequest, VercelResponse } from '@vercel/node';
import { z } from 'zod';
import { resolveAiMode, solveDoubt } from '../src/lib/aiClient.js';
import { verifyFirebaseToken } from '../src/lib/auth.js';
import { sendError } from '../src/lib/http.js';
import { checkAndConsumeQuota } from '../src/lib/quota.js';
import { getSupabaseAdmin } from '../src/lib/supabase.js';

const DoubtSchema = z.object({
  questionText: z.string().min(4).max(4000),
  options: z.array(z.string()).max(6).default([]),
  correctOption: z.string().max(10).default(''),
  selectedOption: z.string().max(10).default(''),
  board: z.string().max(60).default('BSEB'),
  subject: z.string().max(60).default('Physics'),
  medium: z.enum(['en', 'hi', 'both']).default('both'),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const user = await verifyFirebaseToken(req.headers.authorization);
    const parsed = DoubtSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid doubt payload', details: parsed.error.flatten() });
      return;
    }

    const ai = resolveAiMode(req.headers);
    const supabase = getSupabaseAdmin();
    const quota = await checkAndConsumeQuota(user.uid, 'doubt', ai.mode, supabase);

    const answer = await solveDoubt({ ...parsed.data, ai });
    res.status(200).json({
      ...answer,
      aiMode: ai.mode,
      quotaRemaining: quota.remaining,
    });
  } catch (err) {
    sendError(res, err);
  }
}
