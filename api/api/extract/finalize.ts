import type { VercelRequest, VercelResponse } from '@vercel/node';
import { z } from 'zod';
import { verifyFirebaseToken } from '../../src/lib/auth.js';
import { sendError } from '../../src/lib/http.js';
import { hashNormalizedQuestion, mergeQuestions } from '../../src/lib/merger.js';
import { getSupabaseAdmin } from '../../src/lib/supabase.js';
import type { QuestionItem } from '../../src/lib/types.js';

const FinalizeSchema = z.object({
  jobId: z.string().uuid(),
  firebaseTestId: z.string().min(1).max(128).optional(),
  isPublished: z.boolean().default(false),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const user = await verifyFirebaseToken(req.headers.authorization);
    const parsed = FinalizeSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid finalize request', details: parsed.error.flatten() });
      return;
    }

    const { jobId, firebaseTestId, isPublished } = parsed.data;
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

    const { data: chunkRows, error: chunksErr } = await supabase
      .from('extraction_job_chunks')
      .select('chunk_index, extracted_questions')
      .eq('job_id', jobId)
      .eq('status', 'done')
      .order('chunk_index', { ascending: true });

    if (chunksErr) throw new Error(chunksErr.message);

    const rawQuestions: QuestionItem[] = [];
    for (const row of chunkRows ?? []) {
      if (Array.isArray(row.extracted_questions)) {
        rawQuestions.push(...(row.extracted_questions as QuestionItem[]));
      }
    }

    const merged = mergeQuestions(rawQuestions);

    await supabase
      .from('extraction_jobs')
      .update({
        status: 'completed',
        raw_count: merged.rawCount,
        unique_count: merged.uniqueCount,
        duplicates_merged: merged.duplicatesMergedCount,
      })
      .eq('id', jobId);

    // Index searchable questions into Supabase question_bank when a Firebase test ID is provided
    const bankTestId = firebaseTestId || String(job.youtube_video_id || jobId);
    if (merged.questions.length > 0) {
      const bankRows = merged.questions.map((q) => ({
        firebase_test_id: bankTestId,
        question_hash: hashNormalizedQuestion(q.questionText),
        board: String(job.board),
        class_level: String(job.class_level),
        subject: String(job.subject),
        medium: String(job.medium),
        type: q.type,
        question_text: q.questionText.slice(0, 4000),
        options: q.options,
        correct_option: q.correctOption,
        model_answer: q.modelAnswer,
        repeat_count: q.repeatCount,
        timestamps: q.timestamps,
        source_urls: q.mergedSources,
        is_published: isPublished,
      }));
      await supabase
        .from('question_bank')
        .upsert(bankRows, { onConflict: 'firebase_test_id,question_hash' });
    }

    res.status(200).json({
      jobId,
      videoTitle: job.video_title,
      youtubeVideoId: job.youtube_video_id,
      rawCount: merged.rawCount,
      uniqueCount: merged.uniqueCount,
      duplicatesMergedCount: merged.duplicatesMergedCount,
      questions: merged.questions,
    });
  } catch (err) {
    sendError(res, err);
  }
}
