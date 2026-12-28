import { describe, expect, it, vi } from 'vitest';
import {
  NoCaptionsError,
  extractYouTubeVideoId,
  fetchYouTubeTranscript,
  formatTimestamp,
  pickBestCaptionTrack,
} from '../src/lib/youtube.js';

describe('extractYouTubeVideoId', () => {
  it('parses standard watch, youtu.be, shorts, live, embed, and raw IDs', () => {
    expect(extractYouTubeVideoId('https://www.youtube.com/watch?v=dQw4w9WgXcQ')).toBe('dQw4w9WgXcQ');
    expect(extractYouTubeVideoId('https://www.youtube.com/watch?list=PL123&v=dQw4w9WgXcQ&t=90s')).toBe('dQw4w9WgXcQ');
    expect(extractYouTubeVideoId('https://youtu.be/dQw4w9WgXcQ?t=45')).toBe('dQw4w9WgXcQ');
    expect(extractYouTubeVideoId('https://youtube.com/shorts/dQw4w9WgXcQ?feature=share')).toBe('dQw4w9WgXcQ');
    expect(extractYouTubeVideoId('https://www.youtube.com/live/dQw4w9WgXcQ?si=abc')).toBe('dQw4w9WgXcQ');
    expect(extractYouTubeVideoId('https://www.youtube.com/embed/dQw4w9WgXcQ')).toBe('dQw4w9WgXcQ');
    expect(extractYouTubeVideoId('dQw4w9WgXcQ')).toBe('dQw4w9WgXcQ');
  });

  it('returns null for non-YouTube URLs and empty input', () => {
    expect(extractYouTubeVideoId('')).toBeNull();
    expect(extractYouTubeVideoId('https://example.com/video/12345678901')).toBeNull();
    expect(extractYouTubeVideoId('not-a-link')).toBeNull();
  });
});

describe('formatTimestamp', () => {
  it('formats seconds into MM:SS or H:MM:SS', () => {
    expect(formatTimestamp(0)).toBe('00:00');
    expect(formatTimestamp(65)).toBe('01:05');
    expect(formatTimestamp(3725)).toBe('1:02:05');
  });
});

describe('pickBestCaptionTrack', () => {
  const tracks = [
    { languageCode: 'en', kind: 'asr', baseUrl: 'https://t/en-auto', name: 'English (auto)' },
    { languageCode: 'hi', kind: 'asr', baseUrl: 'https://t/hi-auto', name: 'Hindi (auto)' },
    { languageCode: 'en', kind: undefined, baseUrl: 'https://t/en-man', name: 'English' },
  ];

  it('prefers manual Hindi, then manual English, then auto Hindi, then auto English when preferred=hi', () => {
    expect(pickBestCaptionTrack(tracks, 'hi')?.baseUrl).toBe('https://t/en-man');
    const withManualHi = [...tracks, { languageCode: 'hi', kind: undefined, baseUrl: 'https://t/hi-man', name: 'Hindi' }];
    expect(pickBestCaptionTrack(withManualHi, 'hi')?.baseUrl).toBe('https://t/hi-man');
  });

  it('falls back to auto Hindi when no manual track exists and preferred=hi', () => {
    const autoOnly = tracks.filter((t) => t.kind === 'asr');
    expect(pickBestCaptionTrack(autoOnly, 'hi')?.baseUrl).toBe('https://t/hi-auto');
  });

  it('returns null when no tracks exist', () => {
    expect(pickBestCaptionTrack([], 'en')).toBeNull();
  });
});

describe('fetchYouTubeTranscript', () => {
  it('injects [MM:SS] timestamp markers and detects Devanagari Hindi', async () => {
    const mockFetch = vi.fn(async () => ({
      ok: true,
      text: async () => `<html><title>BSEB Class 12 Physics Marathon - YouTube</title></html>`,
    }));

    const mockTranscriptLoader = vi.fn(async () => [
      { text: 'प्रश्न 1 विद्युत आवेश का SI मात्रक क्या है', offset: 0, duration: 5000 },
      { text: 'कूलॉम होता है सही उत्तर', offset: 35000, duration: 4000 },
    ]);

    const res = await fetchYouTubeTranscript('dQw4w9WgXcQ', 'hi', {
      fetchImpl: mockFetch as unknown as typeof fetch,
      fallbackTranscriptLoader: mockTranscriptLoader,
    });

    expect(res.videoTitle).toContain('BSEB Class 12 Physics Marathon');
    expect(res.detectedLang).toBe('hi');
    expect(res.formattedText).toContain('[00:00]');
    expect(res.formattedText).toContain('[00:35]');
    expect(res.formattedText).toContain('विद्युत आवेश');
  });

  it('throws NoCaptionsError(NO_CAPTIONS) honestly when no captions exist', async () => {
    const mockFetch = vi.fn(async () => ({
      ok: true,
      text: async () => `<html><title>Live Marathon</title></html>`,
    }));
    const mockTranscriptLoader = vi.fn(async () => {
      throw new Error('Transcript is disabled on this video');
    });

    await expect(
      fetchYouTubeTranscript('dQw4w9WgXcQ', 'hi', {
        fetchImpl: mockFetch as unknown as typeof fetch,
        fallbackTranscriptLoader: mockTranscriptLoader,
      }),
    ).rejects.toBeInstanceOf(NoCaptionsError);
  });
});
