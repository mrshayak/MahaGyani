export interface ChunkWindow {
  index: number;
  text: string;
}

/**
 * Splits arbitrary-length Hindi/English transcripts into overlapping windows
 * along newline boundaries so questions are never truncated mid-sentence.
 */
export function splitTranscriptIntoChunks(
  rawText: string,
  maxChars = 7500,
  overlapChars = 400,
): ChunkWindow[] {
  const text = rawText.trim();
  if (!text) return [];
  if (text.length <= maxChars) {
    return [{ index: 0, text }];
  }

  const lines = text.split('\n');
  const chunks: ChunkWindow[] = [];
  let buffer: string[] = [];
  let bufferLen = 0;

  for (const line of lines) {
    const lineLen = line.length + 1;
    if (buffer.length > 0 && bufferLen + lineLen > maxChars) {
      chunks.push({ index: chunks.length, text: buffer.join('\n').trim() });

      // Keep trailing lines up to overlapChars to catch questions spanning boundaries
      const overlap: string[] = [];
      let overlapLen = 0;
      for (let i = buffer.length - 1; i >= 0; i--) {
        const candidate = buffer[i];
        if (overlapLen + candidate.length + 1 > overlapChars && overlap.length > 0) break;
        overlap.unshift(candidate);
        overlapLen += candidate.length + 1;
      }
      buffer = overlap;
      bufferLen = overlapLen;
    }

    // Handle abnormally long single lines safely
    if (line.length > maxChars) {
      if (buffer.length > 0) {
        chunks.push({ index: chunks.length, text: buffer.join('\n').trim() });
        buffer = [];
        bufferLen = 0;
      }
      let pos = 0;
      while (pos < line.length) {
        const end = Math.min(pos + maxChars, line.length);
        chunks.push({ index: chunks.length, text: line.slice(pos, end).trim() });
        if (end >= line.length) break;
        pos = Math.max(end - overlapChars, pos + 1);
      }
      continue;
    }

    buffer.push(line);
    bufferLen += lineLen;
  }

  if (buffer.length > 0) {
    const tail = buffer.join('\n').trim();
    if (tail) chunks.push({ index: chunks.length, text: tail });
  }

  return chunks;
}
