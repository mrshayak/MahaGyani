import { CheckCircle2, ExternalLink, RefreshCw, Trash2 } from 'lucide-react';
import { useMemo, useState } from 'react';
import { ConfirmModal } from '../components/ConfirmModal.tsx';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { supabase } from '../lib/supabase.ts';
import type { CachedTestRow } from '../types/admin.ts';

export function CacheVaultPage() {
  const { t, tests, searchQuery, refreshAll, toast } = useAdmin();
  const [clearing, setClearing] = useState<CachedTestRow | null>(null);

  const cachedRows = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return tests
      .filter((r) => !r.is_deleted)
      .filter(
        (r) =>
          !q ||
          r.title.toLowerCase().includes(q) ||
          (r.video_id ?? '').toLowerCase().includes(q) ||
          r.creator_name.toLowerCase().includes(q),
      );
  }, [tests, searchQuery]);

  const handleForceReextract = async (row: CachedTestRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase
      .from('cached_tests')
      .update({ force_reextract_requested: true, updated_at: new Date().toISOString() })
      .eq('id', row.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('reextractQueued'), 'info');
    await refreshAll();
  };

  const handleClearCache = async (row: CachedTestRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase.from('cached_tests').delete().eq('id', row.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  return (
    <div className="bento-card bento-shadow overflow-hidden">
      <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-4">
        <h2 className="text-base font-bold text-[#0F172A]">{t('cacheVaultTitle')}</h2>
        <span className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-bold text-[#059669]">
          {cachedRows.length} • {t('zeroApiCost')}
        </span>
      </div>

      {cachedRows.length === 0 ? (
        <div className="px-6 py-16 text-center text-sm font-semibold text-[#64748B]">
          {t('noCachedLinks')}
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[11px] font-bold tracking-wide text-[#64748B] uppercase">
              <tr>
                <th className="px-5 py-3">{t('colVideo')}</th>
                <th className="px-4 py-3">{t('uniqueLabel')}</th>
                <th className="px-4 py-3">{t('colReuse')}</th>
                <th className="px-4 py-3">{t('colStatus')}</th>
                <th className="px-5 py-3 text-right">{t('colActions')}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {cachedRows.map((row) => {
                const sourceLink =
                  row.source_url || (row.video_id ? `https://youtu.be/${row.video_id}` : null);
                return (
                  <tr key={row.id} className="hover:bg-[#F8FAFC]">
                    <td className="px-5 py-3.5">
                      <div className="font-bold text-[#0F172A]">{row.title}</div>
                      <div className="mt-0.5 font-mono text-xs text-[#64748B]">
                        {row.video_id ?? 'PDF / Text'} • {row.creator_name}
                      </div>
                    </td>
                    <td className="px-4 py-3.5 font-bold text-[#0F172A]">{row.unique_count} Qs</td>
                    <td className="px-4 py-3.5 whitespace-nowrap">
                      <span className="rounded-full bg-[#EEF3FF] px-2.5 py-1 text-xs font-bold text-[#2563EB]">
                        {row.plays_count}x {t('reusedSuffix')} • {t('zeroApiCost')}
                      </span>
                    </td>
                    <td className="px-4 py-3.5">
                      {row.is_verified ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-bold text-[#059669]">
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          {t('verified')}
                        </span>
                      ) : (
                        <span className="rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-bold text-[#B45309]">
                          {t('pendingReview')}
                        </span>
                      )}
                    </td>
                    <td className="px-5 py-3.5">
                      <div className="flex justify-end gap-1.5">
                        {sourceLink && (
                          <a
                            href={sourceLink}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-2.5 py-1.5 text-xs font-bold text-[#475569] hover:border-[#2563EB] hover:text-[#2563EB]"
                            title={t('viewSource')}
                          >
                            <ExternalLink className="h-3.5 w-3.5" />
                          </a>
                        )}
                        <button
                          type="button"
                          onClick={() => void handleForceReextract(row)}
                          className="inline-flex items-center gap-1 rounded-xl bg-[#EEF3FF] px-3 py-1.5 text-xs font-bold text-[#2563EB] hover:bg-[#DBEAFE]"
                        >
                          <RefreshCw className="h-3.5 w-3.5" />
                          {t('forceReextract')}
                        </button>
                        <button
                          type="button"
                          onClick={() => setClearing(row)}
                          className="inline-flex items-center rounded-xl bg-red-50 p-1.5 text-[#EF4444] hover:bg-[#EF4444] hover:text-white"
                          title={t('clearCache')}
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <ConfirmModal
        open={Boolean(clearing)}
        title={t('confirmClearCacheTitle')}
        body={t('confirmClearCacheBody')}
        confirmLabel={t('clearCache')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={() => (clearing ? handleClearCache(clearing) : Promise.resolve())}
        onClose={() => setClearing(null)}
      />
    </div>
  );
}
