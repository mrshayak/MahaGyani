import crypto from 'node:crypto';
import type { MergeResult, QuestionItem } from './types.js';

const SIMILARITY_THRESHOLD = 0.88;
const QUESTION_PREFIX_REGEX =
  /^(?:q\.?\s*\d+[.):\-]?\s*|\d+[.)]\s*|प्रश्न\s*\d+[.):\-]?\s*)/i;
const NON_CONTENT_REGEX = /[^\p{L}\p{M}\p{N}\s]/gu;
const MULTI_SPACE_REGEX = /\s+/g;
const NUMBER_TOKEN_REGEX = /\d+(?:\.\d+)?/g;

export function normalizeQuestionText(text: string): string {
  return text
    .normalize('NFC')
    .trim()
    .replace(QUESTION_PREFIX_REGEX, '')
    .toLowerCase()
    .replace(NON_CONTENT_REGEX, ' ')
    .replace(MULTI_SPACE_REGEX, ' ')
    .trim();
}

export function hashNormalizedQuestion(text: string): string {
  return crypto.createHash('sha256').update(normalizeQuestionText(text)).digest('hex').slice(0, 24);
}

function extractNumbersSignature(norm: string): string {
  const nums = norm.match(NUMBER_TOKEN_REGEX);
  if (!nums || nums.length === 0) return '';
  return [...nums].sort().join('|');
}

function charTrigrams(norm: string): Map<string, number> {
  const map = new Map<string, number>();
  const padded = `  ${norm}  `;
  if (padded.length < 3) {
    map.set(padded, 1);
    return map;
  }
  for (let i = 0; i <= padded.length - 3; i++) {
    const g = padded.slice(i, i + 3);
    map.set(g, (map.get(g) ?? 0) + 1);
  }
  return map;
}

function cosineSimilarity(a: Map<string, number>, b: Map<string, number>): number {
  if (!a.size || !b.size) return 0;
  let dot = 0;
  let magA = 0;
  let magB = 0;
  for (const [k, va] of a.entries()) {
    magA += va * va;
    const vb = b.get(k);
    if (vb !== undefined) dot += va * vb;
  }
  for (const vb of b.values()) {
    magB += vb * vb;
  }
  if (magA === 0 || magB === 0) return 0;
  return dot / (Math.sqrt(magA) * Math.sqrt(magB));
}

function optionOverlap(a: string[], b: string[]): number {
  const setA = new Set(a.map(normalizeQuestionText).filter(Boolean));
  const setB = new Set(b.map(normalizeQuestionText).filter(Boolean));
  if (!setA.size || !setB.size) return 0;
  let shared = 0;
  for (const item of setA) {
    if (setB.has(item)) shared++;
  }
  return shared / Math.max(setA.size, setB.size);
}

function scoreCompleteness(q: QuestionItem): number {
  let score = Math.min(q.questionText.length, 200);
  score += q.options.filter((o) => o.trim().length > 0).length * 20;
  if (q.correctOption.trim()) score += 40;
  if (q.modelAnswer.trim()) score += 30;
  return score;
}

function dedupeList(items: string[]): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of items) {
    const val = raw.trim();
    if (!val || seen.has(val)) continue;
    seen.add(val);
    out.push(val);
  }
  return out;
}

export function mergeQuestions(incoming: QuestionItem[]): MergeResult {
  const valid = incoming.filter((q) => q.questionText.trim().length >= 4);
  if (!valid.length) {
    return { rawCount: 0, uniqueCount: 0, duplicatesMergedCount: 0, questions: [] };
  }

  const canonical: QuestionItem[] = [];
  const norms: string[] = [];
  const numSigs: string[] = [];
  const gramsList: Array<Map<string, number>> = [];

  valid.forEach((raw, idx) => {
    const cleanText = raw.questionText.trim();
    const norm = normalizeQuestionText(cleanText);
    const numSig = extractNumbersSignature(norm);
    const grams = charTrigrams(norm);

    let matchIndex = -1;
    for (let i = 0; i < canonical.length; i++) {
      const existing = canonical[i];
      if (existing.type !== raw.type) continue;

      if (norm === norms[i]) {
        matchIndex = i;
        break;
      }

      // Guard: never collapse numerically distinct physics/maths questions
      if (numSig && numSigs[i] && numSig !== numSigs[i]) {
        continue;
      }

      const sim = cosineSimilarity(grams, gramsList[i]);
      const optBonus =
        raw.type === 'objective' && existing.options.length > 0 && raw.options.length > 0
          ? optionOverlap(existing.options, raw.options)
          : 0;
      const combined = Math.max(sim, sim * 0.82 + optBonus * 0.18);
      if (combined >= SIMILARITY_THRESHOLD) {
        matchIndex = i;
        break;
      }
    }

    if (matchIndex >= 0) {
      const prev = canonical[matchIndex];
      const keepNew = scoreCompleteness(raw) > scoreCompleteness(prev);
      canonical[matchIndex] = {
        ...prev,
        questionText: keepNew ? cleanText : prev.questionText,
        options:
          raw.options.length >= prev.options.length && raw.options.some((o) => o.trim())
            ? raw.options
            : prev.options,
        correctOption: prev.correctOption || raw.correctOption,
        modelAnswer: raw.modelAnswer.length > prev.modelAnswer.length ? raw.modelAnswer : prev.modelAnswer,
        repeatCount: prev.repeatCount + Math.max(1, raw.repeatCount || 1),
        timestamps: dedupeList([...prev.timestamps, ...raw.timestamps]),
        mergedSources: dedupeList([...prev.mergedSources, ...raw.mergedSources]),
      };
      if (keepNew) {
        norms[matchIndex] = norm;
        numSigs[matchIndex] = numSig;
        gramsList[matchIndex] = grams;
      }
    } else {
      canonical.push({
        ...raw,
        id: raw.id || `q_${idx + 1}_${crypto.randomUUID().slice(0, 6)}`,
        questionText: cleanText,
        repeatCount: Math.max(1, raw.repeatCount || 1),
        timestamps: dedupeList(raw.timestamps),
        mergedSources: dedupeList(raw.mergedSources),
        orderIndex: canonical.length,
      });
      norms.push(norm);
      numSigs.push(numSig);
      gramsList.push(grams);
    }
  });

  return {
    rawCount: valid.length,
    uniqueCount: canonical.length,
    duplicatesMergedCount: Math.max(0, valid.length - canonical.length),
    questions: canonical,
  };
}
