import { BadgeCheck, Ban, Flame, ShieldAlert, Trash2, UsersRound, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import { ConfirmModal } from '../components/ConfirmModal.tsx';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { supabase } from '../lib/supabase.ts';
import type { SquadRow, StudentRow } from '../types/admin.ts';

type FilterKey = 'ALL' | 'BSEB' | 'UP' | 'CBSE' | 'CREATORS' | 'FLAGGED';

export function UsersSquadsPage() {
  const { t, students, squads, searchQuery, refreshAll, toast } = useAdmin();
  const [filter, setFilter] = useState<FilterKey>('ALL');
  const [banTarget, setBanTarget] = useState<StudentRow | null>(null);
  const [disbandTarget, setDisbandTarget] = useState<SquadRow | null>(null);
  const [inspectSquad, setInspectSquad] = useState<SquadRow | null>(null);

  const filteredStudents = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return students
      .filter((s) => {
        if (filter === 'BSEB') return s.board.toLowerCase().includes('bseb') || s.board.toLowerCase().includes('bihar');
        if (filter === 'UP') return s.board.toLowerCase().includes('up');
        if (filter === 'CBSE') return s.board.toLowerCase().includes('cbse');
        if (filter === 'CREATORS') return s.published_tests_count > 0 || s.is_verified_creator;
        if (filter === 'FLAGGED') return s.is_flagged || s.is_banned;
        return true;
      })
      .filter(
        (s) =>
          !q ||
          s.display_name.toLowerCase().includes(q) ||
          s.board.toLowerCase().includes(q) ||
          s.class_level.toLowerCase().includes(q),
      );
  }, [students, filter, searchQuery]);

  const filteredSquads = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return squads.filter(
      (sq) =>
        !q ||
        sq.name.toLowerCase().includes(q) ||
        sq.invite_code.toLowerCase().includes(q) ||
        sq.board.toLowerCase().includes(q),
    );
  }, [squads, searchQuery]);

  const toggleVerifyCreator = async (s: StudentRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase
      .from('students')
      .update({ is_verified_creator: !s.is_verified_creator })
      .eq('id', s.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const toggleBanUser = async (s: StudentRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase
      .from('students')
      .update({ is_banned: !s.is_banned })
      .eq('id', s.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const disbandSquad = async (sq: SquadRow) => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase.from('squads').update({ is_disbanded: true }).eq('id', sq.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const filterChips: Array<{ key: FilterKey; label: string }> = [
    { key: 'ALL', label: t('filterAll') },
    { key: 'BSEB', label: t('filterBSEB') },
    { key: 'UP', label: t('filterUP') },
    { key: 'CBSE', label: t('filterCBSE') },
    { key: 'CREATORS', label: t('filterCreators') },
    { key: 'FLAGGED', label: t('filterFlagged') },
  ];

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-3">
      {/* Students Table (2 cols) */}
      <section className="bento-card bento-shadow overflow-hidden xl:col-span-2">
        <div className="border-b border-[#E2E8F0] px-5 py-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-[#0F172A]">
              {t('activeStudents')} ({students.length.toLocaleString('en-IN')})
            </h2>
          </div>
          <div className="mt-3 flex flex-wrap gap-1.5">
            {filterChips.map((chip) => (
              <button
                key={chip.key}
                type="button"
                onClick={() => setFilter(chip.key)}
                className={`rounded-full px-3.5 py-1 text-xs font-bold transition ${
                  filter === chip.key
                    ? 'royal-gradient text-white shadow-xs'
                    : 'bg-[#F4F7FC] text-[#475569] hover:bg-[#EEF3FF] hover:text-[#2563EB]'
                }`}
              >
                {chip.label}
              </button>
            ))}
          </div>
        </div>

        {filteredStudents.length === 0 ? (
          <div className="px-6 py-14 text-center text-sm font-semibold text-[#64748B]">
            {t('noStudentsFound')}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-[11px] font-bold tracking-wide text-[#64748B] uppercase">
                <tr>
                  <th className="px-5 py-3">{t('colStudent')}</th>
                  <th className="px-4 py-3">{t('colBoard')}</th>
                  <th className="px-4 py-3">{t('colTests')}</th>
                  <th className="px-4 py-3">{t('colStatus')}</th>
                  <th className="px-5 py-3 text-right">{t('colActions')}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E2E8F0]">
                {filteredStudents.map((s) => (
                  <tr key={s.id} className="hover:bg-[#F8FAFC]">
                    <td className="px-5 py-3">
                      <div className="flex items-center gap-2.5">
                        <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-[#EEF3FF] text-xs font-bold text-[#2563EB]">
                          {s.display_name.slice(0, 2).toUpperCase()}
                        </div>
                        <span className="font-bold text-[#0F172A]">{s.display_name}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold text-[#475569]">
                      {s.board} • {s.class_level}
                    </td>
                    <td className="px-4 py-3 text-xs font-bold text-[#0F172A]">
                      {s.published_tests_count} {t('colTests')}
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap gap-1">
                        {s.is_banned ? (
                          <span className="rounded-full bg-red-50 px-2.5 py-0.5 text-[11px] font-bold text-[#EF4444]">
                            {t('bannedBadge')}
                          </span>
                        ) : s.is_flagged ? (
                          <span className="inline-flex items-center gap-1 rounded-full bg-red-50 px-2.5 py-0.5 text-[11px] font-bold text-[#EF4444]">
                            <ShieldAlert className="h-3 w-3" />
                            {t('flaggedBadge')}
                          </span>
                        ) : s.is_verified_creator ? (
                          <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-[11px] font-bold text-[#059669]">
                            <BadgeCheck className="h-3.5 w-3.5" />
                            {t('verified')}
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-[11px] font-bold text-[#B45309]">
                            <Flame className="h-3 w-3 text-[#F59E0B]" />
                            {s.streak_days}d {t('streakLabel')}
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-5 py-3">
                      <div className="flex justify-end gap-1.5">
                        <button
                          type="button"
                          onClick={() => void toggleVerifyCreator(s)}
                          className="rounded-xl border border-[#E2E8F0] bg-white px-2.5 py-1.5 text-xs font-bold text-[#2563EB] hover:bg-[#EEF3FF]"
                          title={t('verifyCreator')}
                        >
                          <BadgeCheck className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setBanTarget(s)}
                          className={`inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-bold transition ${
                            s.is_banned
                              ? 'bg-emerald-50 text-[#059669] hover:bg-emerald-100'
                              : 'bg-red-50 text-[#EF4444] hover:bg-[#EF4444] hover:text-white'
                          }`}
                        >
                          <Ban className="h-3.5 w-3.5" />
                          {s.is_banned ? t('unbanBtn') : t('banBtn')}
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

      {/* 4–5 Member Squads Monitor */}
      <section className="bento-card bento-shadow overflow-hidden">
        <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-4">
          <h2 className="text-base font-bold text-[#0F172A]">
            {t('activeSquads')} ({squads.length})
          </h2>
          <UsersRound className="h-4.5 w-4.5 text-[#2563EB]" />
        </div>

        {filteredSquads.length === 0 ? (
          <div className="px-6 py-14 text-center text-sm font-semibold text-[#64748B]">
            {t('noSquadsFound')}
          </div>
        ) : (
          <div className="divide-y divide-[#E2E8F0]">
            {filteredSquads.map((sq, idx) => (
              <div key={sq.id} className="flex items-center justify-between gap-3 px-5 py-3.5 hover:bg-[#F8FAFC]">
                <div className="flex min-w-0 items-center gap-3">
                  <span className="w-6 text-xs font-extrabold text-[#64748B]">#{idx + 1}</span>
                  <div className="min-w-0">
                    <div className="truncate text-sm font-bold text-[#0F172A]">{sq.name}</div>
                    <div className="truncate text-[11px] font-medium text-[#64748B]">
                      {t('inviteCode')} {sq.invite_code} • {sq.member_count}/{sq.max_members} • {sq.weekly_avg_score} {t('avgScore')} • {sq.completion_pct}%
                    </div>
                  </div>
                </div>
                <div className="flex shrink-0 gap-1">
                  <button
                    type="button"
                    onClick={() => setInspectSquad(sq)}
                    className="rounded-xl border border-[#E2E8F0] bg-white px-2.5 py-1.5 text-xs font-bold text-[#2563EB] hover:bg-[#EEF3FF]"
                  >
                    {t('inspectBtn')}
                  </button>
                  <button
                    type="button"
                    onClick={() => setDisbandTarget(sq)}
                    className="rounded-xl bg-red-50 p-1.5 text-[#EF4444] hover:bg-[#EF4444] hover:text-white"
                    title={t('disbandBtn')}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Squad Roster Modal */}
      {inspectSquad && (
        <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/40 p-4 backdrop-blur-xs sm:items-center">
          <div className="bento-card bento-shadow w-full max-w-md p-6">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-[#0F172A]">
                {inspectSquad.name} ({inspectSquad.member_count}/{inspectSquad.max_members})
              </h3>
              <button type="button" onClick={() => setInspectSquad(null)} className="rounded-lg p-1 text-[#64748B] hover:bg-slate-100">
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mt-1 text-xs font-medium text-[#64748B]">
              {t('inviteCode')}: {inspectSquad.invite_code} • {inspectSquad.board}
            </p>
            <div className="mt-4 space-y-2">
              {(inspectSquad.members ?? []).length === 0 ? (
                <p className="text-xs text-[#64748B]">{t('squadMembersTitle')} — 0</p>
              ) : (
                inspectSquad.members.map((m) => (
                  <div key={m.id} className="flex items-center justify-between rounded-xl bg-[#F4F7FC] px-3 py-2 text-sm">
                    <span className="font-semibold text-[#0F172A]">{m.name}</span>
                    <span className="text-xs font-bold text-[#2563EB]">{m.score ?? 0}%</span>
                  </div>
                ))
              )}
            </div>
            <button
              type="button"
              onClick={() => setInspectSquad(null)}
              className="mt-5 w-full rounded-xl border border-[#E2E8F0] py-2.5 text-sm font-semibold text-[#475569]"
            >
              {t('closeBtn')}
            </button>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(banTarget)}
        title={t('confirmBanTitle')}
        body={t('confirmBanBody')}
        confirmLabel={banTarget?.is_banned ? t('unbanBtn') : t('banBtn')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={() => (banTarget ? toggleBanUser(banTarget) : Promise.resolve())}
        onClose={() => setBanTarget(null)}
      />

      <ConfirmModal
        open={Boolean(disbandTarget)}
        title={t('confirmDisbandTitle')}
        body={t('confirmDisbandBody')}
        confirmLabel={t('disbandBtn')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={() => (disbandTarget ? disbandSquad(disbandTarget) : Promise.resolve())}
        onClose={() => setDisbandTarget(null)}
      />
    </div>
  );
}
