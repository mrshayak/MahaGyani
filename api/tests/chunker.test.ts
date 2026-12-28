import { describe, expect, it } from 'vitest';
import { splitTranscriptIntoChunks } from '../src/lib/chunker.js';

describe('splitTranscriptIntoChunks', () => {
  it('returns empty array for blank input', () => {
    expect(splitTranscriptIntoChunks('   \n\t  ')).toEqual([]);
  });

  it('returns single chunk when text fits under maxChars', () => {
    const chunks = splitTranscriptIntoChunks('Q1. What is Ohm law?\nV = IR', 500, 50);
    expect(chunks).toHaveLength(1);
    expect(chunks[0].index).toBe(0);
    expect(chunks[0].text).toContain('Ohm law');
  });

  it('splits long Hindi & English transcript on newline boundaries with overlap', () => {
    const lines = Array.from({ length: 40 }, (_, i) => `[00:${String(i).padStart(2, '0')}] प्रश्न ${i + 1}: विद्युत धारा का SI मात्रक क्या होता है?`);
    const text = lines.join('\n');
    const chunks = splitTranscriptIntoChunks(text, 400, 80);

    expect(chunks.length).toBeGreaterThan(3);
    chunks.forEach((c, idx) => {
      expect(c.index).toBe(idx);
      expect(c.text.length).toBeGreaterThan(0);
    });
    // Overlap ensures boundary line appears in consecutive chunks
    const firstTailLine = chunks[0].text.split('\n').pop()!;
    expect(chunks[1].text).toContain(firstTailLine);
  });
});
