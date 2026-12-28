import type { VercelRequest, VercelResponse } from '@vercel/node';
import { z } from 'zod';
import { sendError } from '../src/lib/http.js';

const SendApkSchema = z.object({
  recipientEmail: z.string().email(),
  versionName: z.string().min(1).max(40),
  downloadUrl: z.string().url(),
  note: z.string().max(500).default(''),
});

/**
 * Sends a direct MahaGyani Android APK download link to any email using Resend API.
 * Uses a direct HTTPS download URL so 30MB+ APKs never bounce off Gmail's 25MB attachment limit.
 *
 * Required Vercel env vars:
 *   RESEND_API_KEY
 *   RESEND_FROM_EMAIL (e.g. "MahaGyani <noreply@yourdomain.com>")
 *   ADMIN_API_SECRET  (optional shared secret header X-Admin-Secret)
 */
export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const requiredSecret = process.env.ADMIN_API_SECRET;
    if (requiredSecret && req.headers['x-admin-secret'] !== requiredSecret) {
      res.status(401).json({ error: 'Unauthorized', code: 'UNAUTHORIZED' });
      return;
    }

    const parsed = SendApkSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid email payload', details: parsed.error.flatten() });
      return;
    }

    const apiKey = process.env.RESEND_API_KEY;
    const fromEmail = process.env.RESEND_FROM_EMAIL || 'MahaGyani <onboarding@resend.dev>';
    if (!apiKey) {
      res.status(501).json({
        error: 'RESEND_API_KEY is not configured on the API server yet. Use the Mail App / Copy Link button instead.',
        code: 'EMAIL_NOT_CONFIGURED',
      });
      return;
    }

    const { recipientEmail, versionName, downloadUrl, note } = parsed.data;
    const html = `
      <div style="font-family: 'Plus Jakarta Sans', Arial, sans-serif; max-width: 560px; margin: 0 auto; background: #F4F7FC; padding: 24px;">
        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 20px; padding: 28px;">
          <h2 style="color: #2563EB; margin: 0 0 8px;">⚡ MahaGyani Android App (${versionName})</h2>
          <p style="color: #475569; font-size: 14px; line-height: 1.6;">
            Here is your direct download link for the <strong>MahaGyani</strong> Android APK.
          </p>
          ${note ? `<p style="background: #EEF3FF; color: #1E3A8A; padding: 12px 14px; border-radius: 12px; font-size: 13px;">${note.replace(/</g, '&lt;')}</p>` : ''}
          <a href="${downloadUrl}" style="display: inline-block; margin: 16px 0; background: linear-gradient(135deg, #2563EB, #3B82F6); color: #FFFFFF; text-decoration: none; padding: 13px 24px; border-radius: 14px; font-weight: 700; font-size: 14px;">
            Download MahaGyani APK
          </a>
          <p style="color: #64748B; font-size: 12px; line-height: 1.6;">
            Install tip: Open the downloaded <code>.apk</code> file on Android and allow "Install from unknown sources" if prompted.
          </p>
          <p style="color: #94A3B8; font-size: 11px; margin-top: 20px;">MahaGyani • Direct App Distribution</p>
        </div>
      </div>
    `;

    const resp = await fetch('https://api.resend.com/emails', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${apiKey}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        from: fromEmail,
        to: [recipientEmail],
        subject: `MahaGyani Android APK (${versionName}) — Direct Download`,
        html,
      }),
    });

    const data = await resp.json();
    if (!resp.ok) {
      res.status(502).json({ error: data?.message || 'Email delivery failed' });
      return;
    }

    res.status(200).json({ ok: true, id: data?.id ?? null });
  } catch (err) {
    sendError(res, err);
  }
}
