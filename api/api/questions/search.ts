import type { VercelRequest, VercelResponse } from '@vercel/node';
import { sendError } from '../../src/lib/http.js';
import { getSupabaseAdmin } from '../../src/lib/supabase.js';

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'GET') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const q = typeof req.query.q === 'string' ? req.query.q.trim() : '';
    const board = typeof req.query.board === 'string' ? req.query.board.trim() : '';
    const subject = typeof req.query.subject === 'string' ? req.query.subject.trim() : '';
    const classLevel = typeof req.query.classLevel === 'string' ? req.query.classLevel.trim() : '';
    const limit = Math.min(Math.max(Number(req.query.limit ?? 30) || 30, 1), 100);

    const supabase = getSupabaseAdmin();
    let query = supabase
      .from('question_bank')
      .select(
        'id, firebase_test_id, board, class_level, subject, chapter, exam_year, medium, type, question_text, options, correct_option, repeat_count, timestamps',
      )
      .eq('is_published', true)
      .order('repeat_count', { ascending: false })
      .limit(limit);

    if (board && board !== 'ALL') query = query.eq('board', board);
    if (subject && subject !== 'ALL') query = query.eq('subject', subject);
    if (classLevel && classLevel !== 'ALL') query = query.eq('class_level', classLevel);
    if (q) query = query.ilike('question_text', `%${q}%`);

    const { data, error } = await query;
    if (error) throw new Error(error.message);

    res.status(200).json({ count: data?.length ?? 0, results: data ?? [] });
  } catch (err) {
    sendError(res, err);
  }
}
