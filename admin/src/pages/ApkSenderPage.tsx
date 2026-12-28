import {
  CheckCircle2,
  Copy,
  Mail,
  Send,
  Smartphone,
  Upload,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { isSupabaseConfigured, supabase } from '../lib/supabase.ts';

interface ApkReleaseRow {
  id: string;
  version_name: string;
  file_name: string;
  file_size_mb: number;
  download_url: string;
  release_notes: string;
  created_at: string;
}

interface ApkDispatchRow {
  id: string;
  recipient_email: string;
  version_name: string;
  download_url: string;
  delivery_mode: string;
  status: string;
  note: string;
  created_at: string;
}

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, '') || '';

export function ApkSenderPage() {
  const { t, toast } = useAdmin();

  const [versionName, setVersionName] = useState('v1.0.0');
  const [downloadUrl, setDownloadUrl] = useState('');
  const [recipientEmail, setRecipientEmail] = useState('');
  const [note, setNote] = useState('');
  const [uploading, setUploading] = useState(false);
  const [sending, setSending] = useState(false);

  const [releases, setReleases] = useState<ApkReleaseRow[]>([]);
  const [dispatches, setDispatches] = useState<ApkDispatchRow[]>([]);

  const loadHistory = useCallback(async () => {
    if (!supabase || !isSupabaseConfigured) return;
    const [rRes, dRes] = await Promise.all([
      supabase.from('apk_releases').select('*').order('created_at', { ascending: false }).limit(10),
      supabase.from('apk_dispatches').select('*').order('created_at', { ascending: false }).limit(25),
    ]);
    if (!rRes.error && rRes.data) {
      const list = rRes.data as ApkReleaseRow[];
      setReleases(list);
      if (list[0] && !downloadUrl) {
        setDownloadUrl(list[0].download_url);
        setVersionName(list[0].version_name);
      }
    }
    if (!dRes.error && dRes.data) {
      setDispatches(dRes.data as ApkDispatchRow[]);
    }
  }, [downloadUrl]);

  useEffect(() => {
    void loadHistory();
  }, [loadHistory]);

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!supabase || !isSupabaseConfigured) {
      toast(t('supabaseNotConfigured'), 'error');
      return;
    }

    setUploading(true);
    try {
      const safeName = `${Date.now()}_${file.name.replace(/[^A-Za-z0-9._-]/g, '_')}`;
      const { error: upErr } = await supabase.storage
        .from('apks')
        .upload(safeName, file, {
          contentType: 'application/vnd.android.package-archive',
          upsert: true,
        });
      if (upErr) {
        toast(upErr.message, 'error');
        return;
      }

      const { data: pub } = supabase.storage.from('apks').getPublicUrl(safeName);
      const url = pub.publicUrl;
      const sizeMb = Number((file.size / (1024 * 1024)).toFixed(2));

      setDownloadUrl(url);
      await supabase.from('apk_releases').update({ is_latest: false }).eq('is_latest', true);
      await supabase.from('apk_releases').insert({
        version_name: versionName.trim() || 'v1.0.0',
        file_name: file.name,
        file_size_mb: sizeMb,
        download_url: url,
        storage_path: safeName,
        release_notes: note.trim(),
        is_latest: true,
      });

      toast(t('apkUploadSuccess'));
      await loadHistory();
    } finally {
      setUploading(false);
    }
  };

  const logDispatch = async (mode: 'resend' | 'mailto' | 'copy_link', status: string) => {
    if (!supabase || !isSupabaseConfigured || !recipientEmail.trim()) return;
    await supabase.from('apk_dispatches').insert({
      recipient_email: recipientEmail.trim(),
      version_name: versionName.trim() || 'v1.0.0',
      download_url: downloadUrl.trim(),
      delivery_mode: mode,
      status,
      note: note.trim(),
    });
    await loadHistory();
  };

  const handleSendViaApi = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!recipientEmail.trim() || !downloadUrl.trim()) return;
    setSending(true);
    try {
      const endpoint = API_BASE ? `${API_BASE}/api/send-apk-email` : '/api/send-apk-email';
      const resp = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          recipientEmail: recipientEmail.trim(),
          versionName: versionName.trim() || 'v1.0.0',
          downloadUrl: downloadUrl.trim(),
          note: note.trim(),
        }),
      });
      if (!resp.ok) {
        const data = await resp.json().catch(() => ({}));
        toast(data?.error || 'Email API unavailable — use Open Mail App button.', 'error');
        await logDispatch('resend', 'failed');
        return;
      }
      toast(t('apkSentSuccess'));
      await logDispatch('resend', 'sent');
      setRecipientEmail('');
    } catch {
      toast('Email API not deployed yet — use Open Mail App button.', 'info');
    } finally {
      setSending(false);
    }
  };

  const handleOpenMailto = async () => {
    if (!recipientEmail.trim() || !downloadUrl.trim()) {
      toast('Enter recipient email and APK URL first.', 'error');
      return;
    }
    const subject = encodeURIComponent(`MahaGyani Android APK (${versionName})`);
    const body = encodeURIComponent(
      `Hi,\n\nDownload MahaGyani Android App (${versionName}) here:\n${downloadUrl}\n\n${note ? `${note}\n\n` : ''}Install tip: Tap the downloaded .apk file on Android and allow "Install from unknown sources" if prompted.\n\n— MahaGyani`,
    );
    window.open(`mailto:${encodeURIComponent(recipientEmail.trim())}?subject=${subject}&body=${body}`, '_blank');
    await logDispatch('mailto', 'opened_mailto');
    toast(t('apkSentSuccess'), 'info');
  };

  const handleCopyLink = async () => {
    if (!downloadUrl.trim()) return;
    await navigator.clipboard.writeText(downloadUrl.trim());
    toast(t('apkLinkCopied'));
    await logDispatch('copy_link', 'sent');
  };

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-3">
      {/* Main Form Card */}
      <section className="bento-card bento-shadow p-5 sm:p-6 xl:col-span-2">
        <div className="flex items-start gap-3">
          <div className="royal-gradient flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl text-white shadow-sm">
            <Smartphone className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-extrabold text-[#0F172A] sm:text-lg">{t('apkTitle')}</h2>
            <p className="mt-0.5 text-xs text-[#64748B] sm:text-sm">{t('apkSubtitle')}</p>
          </div>
        </div>

        {/* Upload Dropzone */}
        <label className="mt-5 flex cursor-pointer flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed border-[#CBD5E1] bg-[#F8FAFC] px-4 py-6 text-center transition hover:border-[#2563EB] hover:bg-[#EEF3FF]">
          <Upload className="h-6 w-6 text-[#2563EB]" />
          <span className="text-sm font-bold text-[#0F172A]">
            {uploading ? t('loading') : t('apkUploadLabel')}
          </span>
          <span className="text-xs text-[#64748B]">.apk • Supabase Storage (`apks` bucket)</span>
          <input
            type="file"
            accept=".apk,application/vnd.android.package-archive"
            disabled={uploading}
            onChange={(e) => void handleFileUpload(e)}
            className="hidden"
          />
        </label>

        <form onSubmit={(e) => void handleSendViaApi(e)} className="mt-5 space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className="text-xs font-bold text-[#475569]">{t('apkVersionLabel')}</label>
              <input
                type="text"
                value={versionName}
                onChange={(e) => setVersionName(e.target.value)}
                placeholder="v1.0.0"
                className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-white px-3.5 py-2.5 text-sm font-semibold focus:border-[#2563EB] focus:outline-none"
              />
            </div>
            <div className="sm:col-span-2">
              <label className="text-xs font-bold text-[#475569]">{t('apkUrlLabel')}</label>
              <input
                type="url"
                required
                value={downloadUrl}
                onChange={(e) => setDownloadUrl(e.target.value)}
                placeholder="https://.../MahaGyani-release.apk"
                className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-white px-3.5 py-2.5 text-sm focus:border-[#2563EB] focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="text-xs font-bold text-[#475569]">{t('apkRecipientLabel')}</label>
            <input
              type="email"
              required
              value={recipientEmail}
              onChange={(e) => setRecipientEmail(e.target.value)}
              placeholder="student@example.com"
              className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-white px-3.5 py-2.5 text-sm focus:border-[#2563EB] focus:outline-none"
            />
          </div>

          <div>
            <label className="text-xs font-bold text-[#475569]">{t('apkNotesLabel')}</label>
            <textarea
              rows={2}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="New BSEB 12th OMR Arena & Dark Mode included!"
              className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-white px-3.5 py-2.5 text-sm focus:border-[#2563EB] focus:outline-none"
            />
          </div>

          <p className="rounded-xl bg-[#EEF3FF] px-3.5 py-2 text-xs font-medium text-[#1E3A8A]">
            {t('apkFallbackHint')}
          </p>

          <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-3">
            <button
              type="submit"
              disabled={sending || !recipientEmail || !downloadUrl}
              className="royal-gradient flex items-center justify-center gap-2 rounded-xl py-3 text-sm font-bold text-white shadow-sm transition hover:opacity-95 disabled:opacity-50"
            >
              <Send className="h-4 w-4" />
              {sending ? t('loading') : t('apkSendDirectBtn')}
            </button>
            <button
              type="button"
              onClick={() => void handleOpenMailto()}
              className="flex items-center justify-center gap-2 rounded-xl border border-[#2563EB] bg-white py-3 text-sm font-bold text-[#2563EB] transition hover:bg-[#EEF3FF]"
            >
              <Mail className="h-4 w-4" />
              {t('apkOpenMailBtn')}
            </button>
            <button
              type="button"
              onClick={() => void handleCopyLink()}
              disabled={!downloadUrl}
              className="flex items-center justify-center gap-2 rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] py-3 text-sm font-bold text-[#475569] transition hover:border-[#2563EB] hover:text-[#2563EB] disabled:opacity-50"
            >
              <Copy className="h-4 w-4" />
              {t('apkCopyLinkBtn')}
            </button>
          </div>
        </form>
      </section>

      {/* Right Column: Latest Releases & Dispatch History */}
      <section className="space-y-5">
        <div className="bento-card bento-shadow p-5">
          <h3 className="text-sm font-bold text-[#0F172A]">Uploaded APKs ({releases.length})</h3>
          {releases.length === 0 ? (
            <p className="mt-3 text-xs text-[#64748B]">0 APK uploads yet.</p>
          ) : (
            <div className="mt-3 space-y-2">
              {releases.map((r) => (
                <button
                  key={r.id}
                  type="button"
                  onClick={() => {
                    setVersionName(r.version_name);
                    setDownloadUrl(r.download_url);
                  }}
                  className="flex w-full items-center justify-between rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] px-3 py-2.5 text-left transition hover:border-[#2563EB] hover:bg-[#EEF3FF]"
                >
                  <div className="min-w-0">
                    <div className="truncate text-xs font-bold text-[#0F172A]">
                      {r.version_name} • {r.file_name}
                    </div>
                    <div className="text-[11px] text-[#64748B]">{r.file_size_mb} MB</div>
                  </div>
                  <CheckCircle2 className="h-4 w-4 shrink-0 text-[#10B981]" />
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="bento-card bento-shadow p-5">
          <h3 className="text-sm font-bold text-[#0F172A]">{t('apkRecentTitle')}</h3>
          {dispatches.length === 0 ? (
            <p className="mt-3 text-xs text-[#64748B]">{t('apkNoDispatches')}</p>
          ) : (
            <div className="mt-3 space-y-2">
              {dispatches.map((d) => (
                <div key={d.id} className="rounded-xl bg-[#F8FAFC] px-3 py-2 text-xs">
                  <div className="flex items-center justify-between gap-2">
                    <span className="truncate font-bold text-[#0F172A]">{d.recipient_email}</span>
                    <span
                      className={`shrink-0 rounded-full px-2 py-0.5 text-[10px] font-bold ${
                        d.status === 'failed'
                          ? 'bg-red-50 text-[#EF4444]'
                          : 'bg-emerald-50 text-[#059669]'
                      }`}
                    >
                      {d.status}
                    </span>
                  </div>
                  <div className="mt-0.5 text-[11px] text-[#64748B]">
                    {d.version_name} • {d.delivery_mode}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
