import { CheckCircle2, Eye, RotateCcw, Trash2 } from 'lucide-react';
import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ConfirmModal } from '../components/ConfirmModal.tsx';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { supabase } from '../lib/supabase.ts';
import type { CachedTestRow } from '../types/admin.ts';

export function ModerationPage() {
  const { t, tests, searchQuery, refreshAll, toast } = useAdmin();
  const navigate = useNavigate();
  const [statusFilter, setStatusFilter] = useState<'pending' | 'verified' | 'removed'>('pending');
  const [removing, setRemoving] = useState<CachedTestRow | null>(null);

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return tests
      .filter((row) =>
        statusFilter === 'removed'
          ? row.is_deleted || row.moderation_status === 'removed'
          : !row.is_deleted && row.moderation_status === statusFilter,
      )
      .filter(
        (row) =>
          !q ||
          row.title.toLowerCase().includes(q) ||
          row.creator_name.toLowerCase().includes(q) ||
          row.board.toLowerCase().includes(q),
      );
  }, [tests, statusFilter, searchQuery]);

  const updateRow = async (id: string, patch: Partial<CachedTestRow>) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase.from('cached_tests').update(patch).eq('id', id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap gap-2">
        {(['pending', 'verified', 'removed'] as const).map((tab) => (
          <button
            key={tab}
            type="button"
            onClick={() => setStatusFilter(tab)}
            className={`rounded-full px-4 py-2 text-xs font-bold transition ${
              statusFilter === tab
                ? 'royal-gradient text-white shadow-sm'
                : 'border border-[#E2E8F0] bg-white text-[#475569] hover:border-[#2563EB] hover:text-[#2563EB]'
            }`}
          >
            {tab === 'pending' ? t('pendingReview') : tab === 'verified' ? t('verified') : t('removed')}
          </button>
        ))}
      </div>

      <div className="bento-card bento-shadow overflow-hidden">
        {filtered.length === 0 ? (
          <div className="px-6 py-16 text-center text-sm font-semibold text-[#64748B]">
            {statusFilter === 'pending' ? t('noPendingTests') : t('noTestsYet')}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[11px] font-bold tracking-wide text-[#64748B] uppercase">
                <tr>
                  <th className="px-5 py-3">{t('colTest')}</th>
                  <th className="px-4 py-3">{t('colBoard')}</th>
                  <th className="px-4 py-3">{t('colStats')}</th>
                  <th className="px-5 py-3 text-right">{t('colActions')}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E2E8F0]">
                {filtered.map((row) => (
                  <tr key={row.id} className="hover:bg-[#F8FAFC]">
                    <td className="px-5 py-3.5">
                      <div className="font-bold text-[#0F172A]">{row.title}</div>
                      <div className="text-xs text-[#64748B]">
                        {row.creator_name} • {row.plays_count} {t('reusedSuffix')}
                      </div>
                    </td>
                    <td className="px-4 py-3.5">
                      <span className="rounded-full bg-[#EEF3FF] px-2.5 py-0.5 text-[11px] font-bold text-[#2563EB]">
                        {row.board} • {row.class_level}
                      </span>
                    </td>
                    <td className="px-4 py-3.5 text-xs font-bold text-[#059669]">
                      {row.raw_count} → {row.unique_count} ({row.duplicates_merged} merged)
                    </td>
                    <td className="px-5 py-3.5">
                      <div className="flex justify-end gap-1.5">
                        {statusFilter !== 'removed' ? (
                          <>
                            {!row.is_verified && (
                              <button
                                type="button"
                                onClick={() => void updateRow(row.id, { is_verified: true, moderation_status: 'verified' })}
                                className="inline-flex items-center gap-1 rounded-xl bg-emerald-50 px-3 py-1.5 text-xs font-bold text-[#059669] hover:bg-[#10B981] hover:text-white"
                              >
                                <CheckCircle2 className="h-3.5 w-3.5" />
                                {t('verifyBtn')}
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => navigate(`/admin/tests/${row.id}/edit`)}
                              className="inline-flex items-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-3 py-1.5 text-xs font-bold text-[#2563EB] hover:bg-[#EEF3FF]"
                            >
                              <Eye className="h-3.5 w-3.5" />
                              {t('inspectBtn')}
                            </button>
                            <button
                              type="button"
                              onClick={() => setRemoving(row)}
                              className="inline-flex items-center rounded-xl bg-red-50 p-1.5 text-[#EF4444] hover:bg-[#EF4444] hover:text-white"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                            </button>
                          </>
                        ) : (
                          <button
                            type="button"
                            onClick={() => void updateRow(row.id, { is_deleted: false, moderation_status: 'pending' })}
                            className="inline-flex items-center gap-1 rounded-xl bg-[#EEF3FF] px-3 py-1.5 text-xs font-bold text-[#2563EB] hover:bg-[#DBEAFE]"
                          >
                            <RotateCcw className="h-3.5 w-3.5" />
                            {t('restoreBtn')}
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <ConfirmModal
        open={Boolean(removing)}
        title={t('confirmRemoveTestTitle')}
        body={t('confirmRemoveTestBody')}
        confirmLabel={t('removeBtn')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={() =>
          removing
            ? updateRow(removing.id, { is_deleted: true, is_pinned: false, moderation_status: 'removed' })
            : Promise.resolve()
        }
        onClose={() => setRemoving(null)}
      />
    </div>
  );
}
