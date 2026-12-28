import { YoutubeTranscript } from 'youtube-transcript';
import type { LanguagePref } from './types.js';

export interface CaptionTrack {
  languageCode: string;
  kind?: string; // 'asr' for auto-generated
  baseUrl: string;
  name?: string;
}

export interface TranscriptLine {
  text: string;
  offsetMs: number;
  durationMs: number;
}

export interface TranscriptResult {
  videoId: string;
  videoTitle: string;
  detectedLang: LanguagePref;
  formattedText: string;
  lineCount: number;
}

export class NoCaptionsError extends Error {
  public readonly code = 'NO_CAPTIONS';
  public readonly statusCode = 422;

  constructor(message: string) {
    super(message);
    this.name = 'NoCaptionsError';
  }
}

const YOUTUBE_ID_REGEX =
  /(?:youtube\.com\/(?:watch\?(?:.*&)?v=|shorts\/|live\/|embed\/|v\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/i;
const RAW_ID_REGEX = /^[A-Za-z0-9_-]{11}$/;
const DEVANAGARI_REGEX = /[\u0900-\u097F]/;

export function extractYouTubeVideoId(input: string): string | null {
  const trimmed = input.trim();
  if (!trimmed) return null;
  if (RAW_ID_REGEX.test(trimmed)) return trimmed;
  const match = YOUTUBE_ID_REGEX.exec(trimmed);
  return match?.[1] ?? null;
}

export function formatTimestamp(totalSeconds: number): string {
  const s = Math.max(0, Math.floor(totalSeconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const sec = s % 60;
  if (h > 0) {
    return `${h}:${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`;
  }
  return `${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`;
}

export function pickBestCaptionTrack(
  tracks: CaptionTrack[],
  preferred: LanguagePref,
): CaptionTrack | null {
  if (!tracks.length) return null;
  const isManual = (t: CaptionTrack) => t.kind !== 'asr';
  const langMatch = (t: CaptionTrack, code: string) =>
    t.languageCode.toLowerCase() === code || t.languageCode.toLowerCase().startsWith(`${code}-`);

  const priorityOrder: Array<(t: CaptionTrack) => boolean> =
    preferred === 'hi'
      ? [
          (t) => isManual(t) && langMatch(t, 'hi'),
          (t) => isManual(t) && langMatch(t, 'en'),
          (t) => !isManual(t) && langMatch(t, 'hi'),
          (t) => !isManual(t) && langMatch(t, 'en'),
        ]
      : [
          (t) => isManual(t) && langMatch(t, 'en'),
          (t) => isManual(t) && langMatch(t, 'hi'),
          (t) => !isManual(t) && langMatch(t, 'en'),
          (t) => !isManual(t) && langMatch(t, 'hi'),
        ];

  for (const matcher of priorityOrder) {
    const found = tracks.find(matcher);
    if (found) return found;
  }
  return tracks[0];
}

function decodeHtmlEntities(input: string): string {
  return input
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&#(\d+);/g, (_, num) => String.fromCharCode(Number(num)));
}

function extractTitleFromHtml(html: string): string {
  const match = /<title[^>]*>([^<]+)<\/title>/i.exec(html);
  if (!match) return 'YouTube Maha Marathon';
  return decodeHtmlEntities(match[1].replace(/\s*-\s*YouTube\s*$/i, '').trim()) || 'YouTube Maha Marathon';
}

function extractCaptionTracksFromHtml(html: string): CaptionTrack[] {
  const marker = '"captionTracks":';
  const idx = html.indexOf(marker);
  if (idx === -1) return [];
  const start = html.indexOf('[', idx);
  if (start === -1) return [];
  let depth = 0;
  let end = -1;
  for (let i = start; i < html.length; i++) {
    if (html[i] === '[') depth++;
    else if (html[i] === ']') {
      depth--;
      if (depth === 0) {
        end = i + 1;
        break;
      }
    }
  }
  if (end === -1) return [];
  try {
    const raw = JSON.parse(html.slice(start, end)) as Array<Record<string, unknown>>;
    return raw
      .filter((t) => typeof t.baseUrl === 'string' && typeof t.languageCode === 'string')
      .map((t) => ({
        baseUrl: String(t.baseUrl),
        languageCode: String(t.languageCode),
        kind: typeof t.kind === 'string' ? t.kind : undefined,
        name:
          t.name && typeof t.name === 'object' && 'simpleText' in t.name
            ? String((t.name as { simpleText?: unknown }).simpleText ?? '')
            : undefined,
      }));
  } catch {
    return [];
  }
}

function parseTimedTextXml(xml: string): TranscriptLine[] {
  const lines: TranscriptLine[] = [];
  const regex = /<text\s+start="([^"]+)"(?:\s+dur="([^"]+)")?[^>]*>([\s\S]*?)<\/text>/g;
  let match: RegExpExecArray | null;
  while ((match = regex.exec(xml)) !== null) {
    const offsetMs = Math.round(parseFloat(match[1]) * 1000);
    const durationMs = Math.round(parseFloat(match[2] ?? '0') * 1000);
    const cleaned = decodeHtmlEntities(match[3].replace(/<[^>]+>/g, '').replace(/\s+/g, ' ').trim());
    if (cleaned) {
      lines.push({ text: cleaned, offsetMs, durationMs });
    }
  }
  return lines;
}

export function detectLanguageFromText(text: string): LanguagePref {
  const devaMatches = text.match(/[\u0900-\u097F]/g)?.length ?? 0;
  const latinMatches = text.match(/[A-Za-z]/g)?.length ?? 0;
  if (devaMatches > 20 && latinMatches > 40) return 'both';
  if (DEVANAGARI_REGEX.test(text) && devaMatches >= latinMatches * 0.4) return 'hi';
  return 'en';
}

export function formatTranscriptWithTimestamps(lines: TranscriptLine[], bucketSeconds = 30): string {
  if (!lines.length) return '';
  const out: string[] = [];
  let lastBucket = -1;
  for (const line of lines) {
    const sec = Math.floor(line.offsetMs / 1000);
    const bucket = Math.floor(sec / bucketSeconds);
    if (bucket !== lastBucket) {
      out.push(`[${formatTimestamp(sec)}] ${line.text}`);
      lastBucket = bucket;
    } else {
      out.push(line.text);
    }
  }
  return out.join('\n');
}

export interface FetchTranscriptOptions {
  fetchImpl?: typeof fetch;
  fallbackTranscriptLoader?: (
    videoId: string,
    config?: { lang?: string },
  ) => Promise<Array<{ text: string; offset: number; duration: number }>>;
}

export async function fetchYouTubeTranscript(
  videoId: string,
  preferredLang: LanguagePref = 'both',
  options: FetchTranscriptOptions = {},
): Promise<TranscriptResult> {
  const cleanId = extractYouTubeVideoId(videoId);
  if (!cleanId) {
    throw new NoCaptionsError('Invalid YouTube video URL or ID.');
  }

  const fetchImpl = options.fetchImpl ?? fetch;
  const fallbackLoader =
    options.fallbackTranscriptLoader ??
    ((id: string, cfg?: { lang?: string }) => YoutubeTranscript.fetchTranscript(id, cfg));

  let videoTitle = 'YouTube Maha Marathon';
  let lines: TranscriptLine[] = [];

  // Strategy 1: Parse YouTube watch page captionTracks directly
  try {
    const pageResp = await fetchImpl(`https://www.youtube.com/watch?v=${cleanId}&hl=en`, {
      headers: {
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36',
        'Accept-Language': preferredLang === 'hi' ? 'hi,en;q=0.8' : 'en,hi;q=0.8',
      },
    });
    if (pageResp.ok) {
      const html = await pageResp.text();
      videoTitle = extractTitleFromHtml(html);
      const tracks = extractCaptionTracksFromHtml(html);
      const chosen = pickBestCaptionTrack(tracks, preferredLang);
      if (chosen) {
        const capResp = await fetchImpl(chosen.baseUrl);
        if (capResp.ok) {
          const xml = await capResp.text();
          lines = parseTimedTextXml(xml);
        }
      }
    }
  } catch {
    // Fall through to Strategy 2
  }

  // Strategy 2: youtube-transcript timedtext fallback
  if (!lines.length) {
    const langAttempts = preferredLang === 'hi' ? ['hi', 'en', undefined] : ['en', 'hi', undefined];
    for (const lang of langAttempts) {
      try {
        const items = await fallbackLoader(cleanId, lang ? { lang } : undefined);
        if (items && items.length > 0) {
          lines = items
            .map((item) => ({
              text: decodeHtmlEntities(item.text.replace(/\s+/g, ' ').trim()),
              offsetMs: item.offset < 1000 && item.duration < 100 ? Math.round(item.offset * 1000) : Math.round(item.offset),
              durationMs: Math.round(item.duration),
            }))
            .filter((l) => l.text.length > 0);
          if (lines.length) break;
        }
      } catch {
        // Try next language
      }
    }
  }

  if (!lines.length) {
    throw new NoCaptionsError(
      'No captions or transcript were found for this YouTube video. Upload a PDF/TXT notes file, paste transcript text, or explicitly choose Topic AI Practice Mode.',
    );
  }

  const formattedText = formatTranscriptWithTimestamps(lines);
  return {
    videoId: cleanId,
    videoTitle,
    detectedLang: detectLanguageFromText(formattedText),
    formattedText,
    lineCount: lines.length,
  };
}
