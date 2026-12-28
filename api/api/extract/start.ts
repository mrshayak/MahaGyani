import type { VercelRequest, VercelResponse } from '@vercel/node';
import { z } from 'zod';
import { resolveAiMode } from '../../src/lib/aiClient.js';
import { verifyFirebaseToken } from '../../src/lib/auth.js';
import { splitTranscriptIntoChunks } from '../../src/lib/chunker.js';
import { sendError } from '../../src/lib/http.js';
import { checkAndConsumeQuota } from '../../src/lib/quota.js';
import { getSupabaseAdmin } from '../../src/lib/supabase.js';
import { extractYouTubeVideoId, fetchYouTubeTranscript } from '../../src/lib/youtube.js';

const StartSchema = z.object({
  youtubeUrls: z.array(z.string()).max(10).default([]),
  sourceText: z.string().max(1_500_000).default(''),
  title: z.string().max(240).default(''),
  board: z.string().min(1).max(60).default('CBSE'),
  classLevel: z.string().min(1).max(40).default('Class 12'),
  subject: z.string().min(1).max(60).default('Physics'),
  medium: z.enum(['en', 'hi', 'both']).default('both'),
  examPattern: z.string().max(40).default('CBSE_12'),
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const user = await verifyFirebaseToken(req.headers.authorization);
    const parsed = StartSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid request body', details: parsed.error.flatten() });
      return;
    }

    const input = parsed.data;
    const ai = resolveAiMode(req.headers);
    const supabase = getSupabaseAdmin();

    let combinedText = input.sourceText.trim();
    let detectedLang: 'en' | 'hi' | 'both' = input.medium;
    let videoTitle = input.title.trim();
    let primaryVideoId: string | null = null;
    const sourceType: 'youtube' | 'text' = combinedText.length > 0 ? 'text' : 'youtube';

    if (!combinedText) {
      const validIds = input.youtubeUrls
        .map((u) => extractYouTubeVideoId(u))
        .filter((id): id is string => Boolean(id));

      if (!validIds.length) {
        res.status(400).json({
          error: 'Provide at least one valid YouTube link or paste transcript/PDF text.',
          code: 'INVALID_INPUT',
        });
        return;
      }

      primaryVideoId = validIds[0];
      const parts: string[] = [];
      for (const vid of validIds.slice(0, 5)) {
        const transcript = await fetchYouTubeTranscript(vid, input.medium);
        if (!videoTitle) videoTitle = transcript.videoTitle;
        detectedLang = transcript.detectedLang;
        parts.push(`=== SOURCE: https://youtu.be/${vid} ===\n${transcript.formattedText}`);
      }
      combinedText = parts.join('\n\n');
    }

    // Consume 1 extraction quota unit ONLY after transcript succeeds (honest 422 doesn't burn quota!)
    const quota = await checkAndConsumeQuota(user.uid, 'extraction', ai.mode, supabase);

    const chunks = splitTranscriptIntoChunks(combinedText, 7500, 400);
    if (!chunks.length) {
      res.status(422).json({ error: 'No extractable text found.', code: 'EMPTY_SOURCE' });
      return;
    }

    const { data: job, error: jobErr } = await supabase
      .from('extraction_jobs')
      .insert({
        firebase_uid: user.uid,
        youtube_video_id: primaryVideoId,
        video_title: videoTitle || `${input.board} ${input.subject} Marathon`,
        source_type: sourceType,
        source_urls: input.youtubeUrls.slice(0, 10),
        detected_lang: detectedLang,
        board: input.board,
        class_level: input.classLevel,
        subject: input.subject,
        medium: input.medium,
        exam_pattern: input.examPattern,
        ai_mode: ai.mode,
        status: 'extracting',
        total_chunks: chunks.length,
        completed_chunks: 0,
      })
      .select('id, video_title, detected_lang, total_chunks')
      .single();

    if (jobErr || !job) {
      throw new Error(`Failed to create extraction job: ${jobErr?.message ?? 'unknown'}`);
    }

    const chunkRows = chunks.map((c) => ({
      job_id: job.id,
      chunk_index: c.index,
      chunk_text: c.text,
      status: 'pending',
    }));

    const { error: chunkErr } = await supabase.from('extraction_job_chunks').insert(chunkRows);
    if (chunkErr) {
      throw new Error(`Failed to enqueue transcript chunks: ${chunkErr.message}`);
    }

    res.status(200).json({
      jobId: job.id,
      videoTitle: job.video_title,
      detectedLang: job.detected_lang,
      totalChunks: job.total_chunks,
      aiMode: ai.mode,
      quotaRemaining: quota.remaining,
    });
  } catch (err) {
    sendError(res, err);
  }
}
