import type { VercelRequest, VercelResponse } from '@vercel/node';
import pdfParse from 'pdf-parse';
import { z } from 'zod';
import { verifyFirebaseToken } from '../src/lib/auth.js';
import { sendError } from '../src/lib/http.js';

const ParsePdfSchema = z.object({
  fileName: z.string().max(200).default('notes.pdf'),
  mimeType: z.string().max(100).default('application/pdf'),
  base64Data: z.string().min(4).max(22_000_000), // ~15 MB binary
});

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    await verifyFirebaseToken(req.headers.authorization);
    const parsed = ParsePdfSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid PDF payload', details: parsed.error.flatten() });
      return;
    }

    const buffer = Buffer.from(parsed.data.base64Data, 'base64');
    if (parsed.data.mimeType.startsWith('text/')) {
      const text = buffer.toString('utf-8').trim();
      res.status(200).json({ fileName: parsed.data.fileName, text, charCount: text.length });
      return;
    }

    const result = await pdfParse(buffer);
    const cleanText = result.text.trim();
    if (cleanText.length < 10) {
      res.status(422).json({
        error: 'This PDF appears to be scanned images with no embedded text. Please paste text or upload a searchable PDF.',
        code: 'SCANNED_PDF',
      });
      return;
    }

    res.status(200).json({
      fileName: parsed.data.fileName,
      pages: result.numpages,
      text: cleanText,
      charCount: cleanText.length,
    });
  } catch (err) {
    sendError(res, err);
  }
}
