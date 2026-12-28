import crypto from 'node:crypto';
import { z } from 'zod';
import type { AiMode, AiProvider, LanguagePref, QuestionItem } from './types.js';

export interface ResolvedAiConfig {
  mode: AiMode;
  provider: AiProvider;
  apiKey?: string;
}

export function resolveAiMode(headers: Record<string, string | string[] | undefined>): ResolvedAiConfig {
  const getHeader = (name: string): string => {
    const val = headers[name] ?? headers[name.toLowerCase()];
    if (Array.isArray(val)) return val[0]?.trim() ?? '';
    return typeof val === 'string' ? val.trim() : '';
  };

  const rawProvider = getHeader('x-byok-provider').toLowerCase();
  const apiKey = getHeader('x-byok-key');

  if (apiKey && (rawProvider === 'gemini' || rawProvider === 'openai' || rawProvider === 'anthropic')) {
    return {
      mode: 'byok',
      provider: rawProvider,
      apiKey,
    };
  }

  return {
    mode: 'server',
    provider: 'gemini',
  };
}

const ExtractedQuestionSchema = z.object({
  type: z.enum(['objective', 'subjective']).default('objective'),
  question_text: z.string().min(4),
  options: z.array(z.string()).optional().default([]),
  correct_option: z.string().optional().default(''),
  model_answer: z.string().optional().default(''),
  timestamp: z.string().optional().default(''),
});

const ExtractionResponseSchema = z.object({
  questions: z.array(ExtractedQuestionSchema).default([]),
});

function stripJsonFences(raw: string): string {
  return raw
    .trim()
    .replace(/^```json\s*/i, '')
    .replace(/^```\s*/i, '')
    .replace(/\s*```$/i, '')
    .trim();
}

async function callGemini(prompt: string, apiKey: string, modelName: string): Promise<string> {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelName)}:generateContent?key=${encodeURIComponent(apiKey)}`;
  const resp = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      contents: [{ parts: [{ text: prompt }] }],
      generationConfig: {
        responseMimeType: 'application/json',
        maxOutputTokens: 8192,
      },
    }),
  });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`Gemini error (${resp.status}): ${errText.slice(0, 180)}`);
  }
  const data = (await resp.json()) as {
    candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
  };
  const text = data.candidates?.[0]?.content?.parts?.[0]?.text ?? '';
  if (!text.trim()) throw new Error('Gemini returned empty response.');
  return text;
}

async function callOpenAi(prompt: string, apiKey: string): Promise<string> {
  const resp = await fetch('https://api.openai.com/v1/chat/completions', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${apiKey}`,
    },
    body: JSON.stringify({
      model: 'gpt-4o-mini',
      response_format: { type: 'json_object' },
      messages: [{ role: 'user', content: prompt }],
    }),
  });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`OpenAI error (${resp.status}): ${errText.slice(0, 180)}`);
  }
  const data = (await resp.json()) as {
    choices?: Array<{ message?: { content?: string } }>;
  };
  return data.choices?.[0]?.message?.content ?? '';
}

async function callAnthropic(prompt: string, apiKey: string): Promise<string> {
  const resp = await fetch('https://api.anthropic.com/v1/messages', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-api-key': apiKey,
      'anthropic-version': '2023-06-01',
    },
    body: JSON.stringify({
      model: 'claude-3-5-sonnet-latest',
      max_tokens: 4096,
      messages: [{ role: 'user', content: `${prompt}\nReturn pure JSON only.` }],
    }),
  });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`Anthropic error (${resp.status}): ${errText.slice(0, 180)}`);
  }
  const data = (await resp.json()) as {
    content?: Array<{ text?: string }>;
  };
  return data.content?.[0]?.text ?? '';
}

async function executePrompt(prompt: string, ai: ResolvedAiConfig): Promise<string> {
  if (ai.mode === 'byok' && ai.apiKey) {
    if (ai.provider === 'openai') return callOpenAi(prompt, ai.apiKey);
    if (ai.provider === 'anthropic') return callAnthropic(prompt, ai.apiKey);
    return callGemini(prompt, ai.apiKey, process.env.GEMINI_PRIMARY_MODEL || 'gemini-2.5-flash');
  }

  const serverKey = process.env.GEMINI_API_KEY;
  if (!serverKey) {
    throw new Error('Server GEMINI_API_KEY is not configured. Provide a BYOK key or configure Vercel env.');
  }

  const primary = process.env.GEMINI_PRIMARY_MODEL || 'gemini-2.5-flash';
  const fallback = process.env.GEMINI_FALLBACK_MODEL || 'gemini-2.5-flash-lite';
  try {
    return await callGemini(prompt, serverKey, primary);
  } catch {
    return await callGemini(prompt, serverKey, fallback);
  }
}

export async function extractQuestionsFromChunk(params: {
  chunkText: string;
  chunkIndex: number;
  totalChunks: number;
  sourceLabel: string;
  board: string;
  classLevel: string;
  subject: string;
  medium: LanguagePref;
  ai: ResolvedAiConfig;
}): Promise<QuestionItem[]> {
  const langHint =
    params.medium === 'hi'
      ? 'Preserve Hindi (Devanagari) accurately.'
      : params.medium === 'both'
        ? 'Preserve bilingual Hindi/English phrasing accurately.'
        : 'Output clearly in English while keeping technical terms accurate.';

  const prompt = [
    `You are MahaGyani's precision exam question extractor for ${params.board} (${params.classLevel}, ${params.subject}).`,
    `This is chunk ${params.chunkIndex + 1} of ${params.totalChunks}.`,
    `Extract EVERY SINGLE question (objective MCQ and subjective theory) appearing in this chunk with NO cap and NO truncation.`,
    `If a question repeats with a different timestamp, emit every occurrence with its [MM:SS] or [H:MM:SS] timestamp so our Smart Duplicate Merger counts repeats accurately.`,
    `For objective questions, include 4 clean options (no A)/B) prefix) and correct_option as A, B, C, or D.`,
    `For subjective questions, set options to [] and include a concise model_answer.`,
    langHint,
    `Return ONLY valid JSON: {"questions":[{"type":"objective"|"subjective","question_text":"...","options":["..."],"correct_option":"A","model_answer":"...","timestamp":"00:42"}]}`,
    `SOURCE CHUNK:`,
    params.chunkText,
  ].join('\n');

  const rawText = await executePrompt(prompt, params.ai);
  const parsedJson = JSON.parse(stripJsonFences(rawText));
  const validated = ExtractionResponseSchema.parse(parsedJson);

  return validated.questions.map((q, i) => {
    const cleanOpts = q.options.map((o) => o.trim()).filter(Boolean).slice(0, 4);
    const isObj = q.type === 'objective' && cleanOpts.length >= 2;
    const correct = q.correct_option.trim().toUpperCase().slice(0, 1);
    return {
      id: `q_${params.chunkIndex}_${i}_${crypto.randomUUID().slice(0, 5)}`,
      type: isObj ? 'objective' : 'subjective',
      questionText: q.question_text.trim(),
      options: isObj ? cleanOpts : [],
      correctOption: isObj ? (['A', 'B', 'C', 'D'].includes(correct) ? correct : 'A') : '',
      modelAnswer: q.model_answer.trim(),
      repeatCount: 1,
      timestamps: q.timestamp.trim() ? [q.timestamp.trim()] : [],
      mergedSources: params.sourceLabel ? [params.sourceLabel] : [],
      orderIndex: params.chunkIndex * 1000 + i,
    };
  });
}

const DoubtResponseSchema = z.object({
  hint: z.string(),
  explanation: z.string(),
  key_formula_or_fact: z.string().optional().default(''),
});

export async function solveDoubt(params: {
  questionText: string;
  options: string[];
  correctOption: string;
  selectedOption: string;
  board: string;
  subject: string;
  medium: LanguagePref;
  ai: ResolvedAiConfig;
}): Promise<{ hint: string; explanation: string; keyFormulaOrFact: string }> {
  const langHint =
    params.medium === 'hi'
      ? 'Respond in simple, crisp Hindi (Devanagari script).'
      : params.medium === 'both'
        ? 'Respond in clear bilingual Hinglish (Hindi + English terms).'
        : 'Respond in simple, crisp English.';

  const prompt = [
    `You are a friendly ${params.board} ${params.subject} mentor.`,
    `Question: ${params.questionText}`,
    params.options.length ? `Options: ${params.options.map((o, i) => `${String.fromCharCode(65 + i)}) ${o}`).join(' | ')}` : '',
    params.correctOption ? `Correct Answer: ${params.correctOption}` : '',
    params.selectedOption ? `Student Picked: ${params.selectedOption}` : '',
    langHint,
    `Return ONLY valid JSON: {"hint":"...","explanation":"step-by-step short explanation","key_formula_or_fact":"..."}`,
  ].join('\n');

  const rawText = await executePrompt(prompt, params.ai);
  const validated = DoubtResponseSchema.parse(JSON.parse(stripJsonFences(rawText)));
  return {
    hint: validated.hint,
    explanation: validated.explanation,
    keyFormulaOrFact: validated.key_formula_or_fact,
  };
}
