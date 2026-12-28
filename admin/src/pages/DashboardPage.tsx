import {
  CheckCircle2,
  Eye,
  Flame,
  Gauge,
  Link2,
  Pin,
  Trash2,
  Users,
  UsersRound,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ConfirmModal } from '../components/ConfirmModal.tsx';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { supabase } from '../lib/supabase.ts';
import type { CachedTestRow } from '../types/admin.ts';
import { computeCacheHitMetric } from '../utils/calculations.ts';

export function DashboardPage() {
  const { t, students, tests, squads, searchQuery, refreshAll, toast } = useAdmin();
  const navigate = useNavigate();
  const [removingTest, setRemovingTest] = useState<CachedTestRow | null>(null);

  const liveTests = useMemo(() => tests.filter((x) => !x.is_deleted), [tests]);
  const cacheStats = useMemo(() => computeCacheHitMetric(liveTests), [liveTests]);
  const activeSquadsCount = squads.length;
  const pinnedHero = liveTests.find((x) => x.is_pinned) ?? null;

  const pendingQueue = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return liveTests
      .filter((x) => x.moderation_status === 'pending')
      .filter(
        (x) =>
          !q ||
          x.title.toLowerCase().includes(q) ||
          x.creator_name.toLowerCase().includes(q) ||
          x.board.toLowerCase().includes(q) ||
          x.subject.toLowerCase().includes(q),
      );
  }, [liveTests, searchQuery]);

  const verifiedOptions = useMemo(() => liveTests.filter((x) => x.is_verified), [liveTests]);

  const handleVerify = async (row: CachedTestRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase
      .from('cached_tests')
      .update({ is_verified: true, moderation_status: 'verified', updated_at: new Date().toISOString() })
      .eq('id', row.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const handleSoftDelete = async (row: CachedTestRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase
      .from('cached_tests')
      .update({ is_deleted: true, is_pinned: false, moderation_status: 'removed' })
      .eq('id', row.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const handlePinHero = async (testId: string) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    await supabase.from('cached_tests').update({ is_pinned: false }).eq('is_pinned', true);
    if (testId) {
      const { error } = await supabase
        .from('cached_tests')
        .update({ is_pinned: true, is_verified: true, moderation_status: 'verified' })
        .eq('id', testId);
      if (error) return toast(t('actionError'), 'error');
    }
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const kpis = [
    {
      label: t('kpiStudents'),
      value: students.length.toLocaleString('en-IN'),
      icon: Users,
      tint: 'bg-[#EEF3FF] text-[#2563EB]',
      sub: `${students.filter((s) => s.is_verified_creator).length} ${t('filterCreators')}`,
    },
    {
      label: t('kpiCachedTests'),
      value: liveTests.length.toLocaleString('en-IN'),
      icon: Link2,
      tint: 'bg-emerald-50 text-[#10B981]',
      sub: `${liveTests.filter((x) => x.is_verified).length} ${t('verified')}`,
    },
    {
      label: t('kpiActiveSquads'),
      value: activeSquadsCount.toLocaleString('en-IN'),
      icon: UsersRound,
      tint: 'bg-amber-50 text-[#F59E0B]',
      sub: '4–5 / squad',
    },
    {
      label: t('kpiCacheHit'),
      value: `${cacheStats.hitPercent}%`,
      icon: Gauge,
      tint: 'bg-[#EEF3FF] text-[#2563EB]',
      sub: `${cacheStats.avgReuse}x ${t('reusedSuffix')} • ${t('zeroApiCost')}`,
    },
  ];

  return (
    <div className="space-y-5">
      {/* 4 Live KPI Bento Cards (2x2 on mobile, 4-col on desktop) */}
      <section className="grid grid-cols-2 gap-3 lg:grid-cols-4 lg:gap-4">
        {kpis.map((kpi) => {
          const Icon = kpi.icon;
          return (
            <div key={kpi.label} className="bento-card bento-shadow p-4 lg:p-5">
              <div className="flex items-center justify-between gap-2">
                <span className="truncate text-xs font-semibold text-[#64748B]">{kpi.label}</span>
                <div className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${kpi.tint}`}>
                  <Icon className="h-4.5 w-4.5" />
                </div>
              </div>
              <div className="mt-2.5 text-2xl font-extrabold tracking-tight text-[#0F172A] lg:text-3xl">
                {kpi.value}
              </div>
              <div className="mt-1 truncate text-[11px] font-medium text-[#64748B]">{kpi.sub}</div>
            </div>
          );
        })}
      </section>

      {/* Asymmetric Royal Bento Grid */}
      <div className="grid grid-cols-1 gap-5 xl:grid-cols-3">
        {/* Moderation Queue (2 cols) */}
        <section className="bento-card bento-shadow overflow-hidden xl:col-span-2">
          <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-4">
            <h2 className="text-base font-bold text-[#0F172A]">{t('moderationQueue')}</h2>
            <span className="rounded-full bg-amber-50 px-3 py-1 text-xs font-bold text-[#B45309]">
              {pendingQueue.length} {t('pendingReview')}
            </span>
          </div>

          {pendingQueue.length === 0 ? (
            <div className="flex flex-col items-center justify-center px-6 py-14 text-center">
              <CheckCircle2 className="h-9 w-9 text-[#10B981]" />
              <p className="mt-3 text-sm font-semibold text-[#475569]">{t('noPendingTests')}</p>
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
                  {pendingQueue.map((row) => (
                    <tr key={row.id} className="transition hover:bg-[#F8FAFC]">
                      <td className="px-5 py-3.5">
                        <div className="font-bold text-[#0F172A]">{row.title}</div>
                        <div className="text-xs text-[#64748B]">{row.creator_name}</div>
                      </td>
                      <td className="px-4 py-3.5">
                        <div className="flex flex-wrap gap-1">
                          <span className="rounded-full bg-[#EEF3FF] px-2.5 py-0.5 text-[11px] font-bold text-[#2563EB]">
                            {row.board}
                          </span>
                          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-semibold text-[#475569]">
                            {row.subject}
                          </span>
                        </div>
                      </td>
                      <td className="px-4 py-3.5 whitespace-nowrap">
                        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-bold text-[#059669]">
                          {row.raw_count} → {row.unique_count}
                        </span>
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex items-center justify-end gap-1.5">
                          <button
                            type="button"
                            onClick={() => void handleVerify(row)}
                            className="inline-flex items-center gap-1 rounded-xl bg-emerald-50 px-3 py-1.5 text-xs font-bold text-[#059669] transition hover:bg-[#10B981] hover:text-white"
                          >
                            <CheckCircle2 className="h-3.5 w-3.5" />
                            {t('verifyBtn')}
                          </button>
                          <button
                            type="button"
                            onClick={() => navigate(`/admin/tests/${row.id}/edit`)}
                            className="inline-flex items-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-3 py-1.5 text-xs font-bold text-[#2563EB] transition hover:bg-[#EEF3FF]"
                          >
                            <Eye className="h-3.5 w-3.5" />
                            {t('inspectBtn')}
                          </button>
                          <button
                            type="button"
                            onClick={() => setRemovingTest(row)}
                            className="inline-flex items-center rounded-xl bg-red-50 p-1.5 text-[#EF4444] transition hover:bg-[#EF4444] hover:text-white"
                            title={t('removeBtn')}
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* Pinned Trending Hero Test Card */}
        <section className="royal-gradient flex flex-col justify-between rounded-[20px] p-5 text-white shadow-md">
          <div>
            <div className="flex items-center gap-2 text-xs font-bold tracking-wide text-blue-100 uppercase">
              <Pin className="h-4 w-4" />
              {t('pinnedHero')}
            </div>

            {pinnedHero ? (
              <div className="mt-4 rounded-2xl bg-white/15 p-4 backdrop-blur-xs">
                <div className="flex items-center gap-1.5 text-[11px] font-bold text-amber-300">
                  <Flame className="h-3.5 w-3.5" />
                  #1 Hero • {pinnedHero.board}
                </div>
                <h3 className="mt-1.5 text-base font-extrabold leading-snug">{pinnedHero.title}</h3>
                <p className="mt-1 text-xs text-blue-100">
                  {pinnedHero.unique_count} Qs • {pinnedHero.plays_count} {t('reusedSuffix')}
                </p>
                <div className="mt-3 flex gap-2">
                  <button
                    type="button"
                    onClick={() => navigate(`/admin/tests/${pinnedHero.id}/edit`)}
                    className="flex-1 rounded-xl bg-white px-3 py-2 text-xs font-bold text-[#2563EB] transition hover:bg-blue-50"
                  >
                    {t('inspectBtn')}
                  </button>
                  <button
                    type="button"
                    onClick={() => void handlePinHero('')}
                    className="rounded-xl bg-white/20 px-3 py-2 text-xs font-bold text-white transition hover:bg-white/30"
                  >
                    {t('unpinBtn')}
                  </button>
                </div>
              </div>
            ) : (
              <div className="mt-4 rounded-2xl border border-dashed border-white/35 bg-white/10 p-4 text-xs font-medium text-blue-100">
                {t('noTestsYet')}
              </div>
            )}
          </div>

          <div className="mt-5">
            <label className="text-[11px] font-bold text-blue-100">{t('pinHeroBtn')}</label>
            <select
              value={pinnedHero?.id ?? ''}
              onChange={(e) => void handlePinHero(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-white/25 bg-white/95 px-3 py-2.5 text-xs font-semibold text-[#0F172A] focus:outline-none"
            >
              <option value="">—</option>
              {verifiedOptions.map((opt) => (
                <option key={opt.id} value={opt.id}>
                  {opt.title} ({opt.board} • {opt.unique_count} Qs)
                </option>
              ))}
            </select>
          </div>
        </section>
      </div>

      <ConfirmModal
        open={Boolean(removingTest)}
        title={t('confirmRemoveTestTitle')}
        body={t('confirmRemoveTestBody')}
        confirmLabel={t('removeBtn')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={() => (removingTest ? handleSoftDelete(removingTest) : Promise.resolve())}
        onClose={() => setRemovingTest(null)}
      />
    </div>
  );
}
