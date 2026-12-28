import type { VercelRequest, VercelResponse } from '@vercel/node';
import { z } from 'zod';
import { verifyFirebaseToken } from '../../src/lib/auth.js';
import { sendError } from '../../src/lib/http.js';
import { getSupabaseAdmin } from '../../src/lib/supabase.js';

const AnalyticsSchema = z.object({
  testId: z.string().min(1).max(128),
  board: z.string().min(1).max(60),
  classLevel: z.string().max(40).default(''),
  subject: z.string().min(1).max(60),
  chapter: z.string().max(120).optional(),
  accuracy: z.number().min(0).max(100),
  avgTimePerQ: z.number().min(0).max(3600).default(0),
  correctCount: z.number().int().min(0).max(10000),
  wrongCount: z.number().int().min(0).max(10000),
  skippedCount: z.number().int().min(0).max(10000),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method === 'POST') {
    try {
      const user = await verifyFirebaseToken(req.headers.authorization);
      const parsed = AnalyticsSchema.safeParse(req.body);
      if (!parsed.success) {
        res.status(400).json({ error: 'Invalid analytics payload', details: parsed.error.flatten() });
        return;
      }

      const supabase = getSupabaseAdmin();
      const { error } = await supabase.from('marathon_analytics').insert({
        firebase_uid: user.uid,
        test_id: parsed.data.testId,
        board: parsed.data.board,
        class_level: parsed.data.classLevel,
        subject: parsed.data.subject,
        chapter: parsed.data.chapter ?? null,
        accuracy: parsed.data.accuracy,
        avg_time_per_q: parsed.data.avgTimePerQ,
        correct_count: parsed.data.correctCount,
        wrong_count: parsed.data.wrongCount,
        skipped_count: parsed.data.skippedCount,
      });

      if (error) throw new Error(error.message);
      res.status(201).json({ ok: true });
    } catch (err) {
      sendError(res, err);
    }
    return;
  }

  if (req.method === 'GET') {
    try {
      const user = await verifyFirebaseToken(req.headers.authorization);
      const supabase = getSupabaseAdmin();
      const { data, error } = await supabase
        .from('marathon_analytics')
        .select('subject, chapter, accuracy, wrong_count, created_at')
        .eq('firebase_uid', user.uid)
        .order('created_at', { ascending: false })
        .limit(100);

      if (error) throw new Error(error.message);

      const bySubject = new Map<string, { sum: number; count: number; wrongs: number }>();
      for (const row of data ?? []) {
        const key = String(row.subject);
        const cur = bySubject.get(key) ?? { sum: 0, count: 0, wrongs: 0 };
        cur.sum += Number(row.accuracy ?? 0);
        cur.count += 1;
        cur.wrongs += Number(row.wrong_count ?? 0);
        bySubject.set(key, cur);
      }

      const insights = [...bySubject.entries()]
        .map(([subject, s]) => ({
          subject,
          avgAccuracy: Number((s.sum / Math.max(s.count, 1)).toFixed(1)),
          attempts: s.count,
          totalWrongs: s.wrongs,
        }))
        .sort((a, b) => a.avgAccuracy - b.avgAccuracy);

      res.status(200).json({ weakSubjects: insights });
    } catch (err) {
      sendError(res, err);
    }
    return;
  }

  res.status(405).json({ error: 'Method not allowed' });
}
