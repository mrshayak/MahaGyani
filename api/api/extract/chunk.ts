import type { VercelRequest, VercelResponse } from '@vercel/node';
import { z } from 'zod';
import { extractQuestionsFromChunk, resolveAiMode } from '../../src/lib/aiClient.js';
import { verifyFirebaseToken } from '../../src/lib/auth.js';
import { sendError } from '../../src/lib/http.js';
import { checkAndConsumeQuota } from '../../src/lib/quota.js';
import { getSupabaseAdmin } from '../../src/lib/supabase.js';
import type { LanguagePref } from '../../src/lib/types.js';

const ChunkSchema = z.object({
  jobId: z.string().uuid(),
  chunkIndex: z.number().int().min(0).optional(),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const user = await verifyFirebaseToken(req.headers.authorization);
    const parsed = ChunkSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid chunk request', details: parsed.error.flatten() });
      return;
    }

    const { jobId, chunkIndex } = parsed.data;
    const ai = resolveAiMode(req.headers);
    const supabase = getSupabaseAdmin();

    const { data: job, error: jobErr } = await supabase
      .from('extraction_jobs')
      .select('*')
      .eq('id', jobId)
      .eq('firebase_uid', user.uid)
      .single();

    if (jobErr || !job) {
      res.status(404).json({ error: 'Extraction job not found', code: 'NOT_FOUND' });
      return;
    }

    let query = supabase
      .from('extraction_job_chunks')
      .select('*')
      .eq('job_id', jobId)
      .eq('status', 'pending')
      .order('chunk_index', { ascending: true })
      .limit(1);

    if (chunkIndex !== undefined) {
      query = supabase
        .from('extraction_job_chunks')
        .select('*')
        .eq('job_id', jobId)
        .eq('chunk_index', chunkIndex)
        .limit(1);
    }

    const { data: rows, error: fetchErr } = await query;
    if (fetchErr) throw new Error(fetchErr.message);

    const chunk = rows?.[0];
    if (!chunk) {
      res.status(200).json({ done: true, completedChunks: job.completed_chunks, totalChunks: job.total_chunks });
      return;
    }

    // Enforce server chunk quota (skipped in BYOK mode)
    const quota = await checkAndConsumeQuota(user.uid, 'chunk', ai.mode, supabase);

    await supabase
      .from('extraction_job_chunks')
      .update({ status: 'processing', attempts: Number(chunk.attempts ?? 0) + 1 })
      .eq('id', chunk.id);

    try {
      const questions = await extractQuestionsFromChunk({
        chunkText: String(chunk.chunk_text),
        chunkIndex: Number(chunk.chunk_index),
        totalChunks: Number(job.total_chunks),
        sourceLabel: job.youtube_video_id ? `https://youtu.be/${job.youtube_video_id}` : String(job.video_title).slice(0, 40),
        board: String(job.board),
        classLevel: String(job.class_level),
        subject: String(job.subject),
        medium: (job.medium as LanguagePref) || 'both',
        ai,
      });

      await supabase
        .from('extraction_job_chunks')
        .update({ status: 'done', extracted_questions: questions, last_error: null })
        .eq('id', chunk.id);

      const { count } = await supabase
        .from('extraction_job_chunks')
        .select('id', { count: 'exact', head: true })
        .eq('job_id', jobId)
        .eq('status', 'done');

      const completed = count ?? Number(job.completed_chunks) + 1;
      await supabase
        .from('extraction_jobs')
        .update({ completed_chunks: completed })
        .eq('id', jobId);

      res.status(200).json({
        done: completed >= Number(job.total_chunks),
        chunkIndex: chunk.chunk_index,
        completedChunks: completed,
        totalChunks: job.total_chunks,
        questionsInChunk: questions.length,
        quotaRemaining: quota.remaining,
      });
    } catch (innerErr) {
      const msg = innerErr instanceof Error ? innerErr.message : 'Chunk extraction error';
      await supabase
        .from('extraction_job_chunks')
        .update({ status: 'pending', last_error: msg.slice(0, 400) })
        .eq('id', chunk.id);
      throw innerErr;
    }
  } catch (err) {
    sendError(res, err);
  }
}
