import {
  Clock,
  Download,
  Megaphone,
  RotateCcw,
  Send,
  Settings,
  Trophy,
  Users,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { ConfirmModal } from '../components/ConfirmModal.tsx';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { supabase } from '../lib/supabase.ts';
import {
  buildCsv,
  currentIstWeekLabel,
  downloadCsvFile,
  getSundayResetCountdown,
} from '../utils/calculations.ts';

export function LeaderboardSettingsPage() {
  const { t, students, squads, broadcasts, snapshots, config, refreshAll, toast, lang } = useAdmin();

  const [countdown, setCountdown] = useState(() => getSundayResetCountdown());
  const [confirmReset, setConfirmReset] = useState(false);

  // Broadcast form
  const [audience, setAudience] = useState('ALL');
  const [broadcastTitle, setBroadcastTitle] = useState('');
  const [broadcastBody, setBroadcastBody] = useState('');
  const [sendingBroadcast, setSendingBroadcast] = useState(false);

  // Global App Config form
  const [examDate, setExamDate] = useState(config?.exam_countdown_date ?? '2027-02-01');
  const [mergeThreshold, setMergeThreshold] = useState(config?.duplicate_merge_threshold ?? 88);
  const [bilingualDefault, setBilingualDefault] = useState<'en' | 'hi'>(config?.bilingual_default ?? 'en');
  const [maintenanceMode, setMaintenanceMode] = useState(config?.maintenance_mode ?? false);

  // Change Admin PIN modal
  const [pinModalOpen, setPinModalOpen] = useState(false);
  const [currentPin, setCurrentPin] = useState('');
  const [newPin, setNewPin] = useState('');

  useEffect(() => {
    if (config) {
      setExamDate(config.exam_countdown_date);
      setMergeThreshold(config.duplicate_merge_threshold);
      setBilingualDefault(config.bilingual_default);
      setMaintenanceMode(config.maintenance_mode);
    }
  }, [config]);

  useEffect(() => {
    const id = window.setInterval(() => setCountdown(getSundayResetCountdown()), 30_000);
    return () => window.clearInterval(id);
  }, []);

  const exportTop10Csv = (category: 'squad' | 'topper' | 'creator') => {
    const week = currentIstWeekLabel();
    if (category === 'squad') {
      const top = [...squads].sort((a, b) => b.weekly_points - a.weekly_points).slice(0, 10);
      const csv = buildCsv(
        ['Rank', 'Squad Name', 'Code', 'Board', 'Members', 'Weekly Avg', 'Points'],
        top.map((s, i) => [i + 1, s.name, s.invite_code, s.board, `${s.member_count}/${s.max_members}`, s.weekly_avg_score, s.weekly_points]),
      );
      downloadCsvFile(`mahagyani_top_squads_${week}.csv`, csv);
      return;
    }
    if (category === 'creator') {
      const top = [...students]
        .filter((s) => s.published_tests_count > 0)
        .sort((a, b) => b.published_tests_count - a.published_tests_count)
        .slice(0, 10);
      const csv = buildCsv(
        ['Rank', 'Creator', 'Board', 'Published Tests', 'Weekly Points'],
        top.map((s, i) => [i + 1, s.display_name, s.board, s.published_tests_count, s.weekly_points]),
      );
      downloadCsvFile(`mahagyani_top_creators_${week}.csv`, csv);
      return;
    }
    const top = [...students].sort((a, b) => b.weekly_points - a.weekly_points).slice(0, 10);
    const csv = buildCsv(
      ['Rank', 'Student', 'Board', 'Class', 'Streak', 'Weekly Points'],
      top.map((s, i) => [i + 1, s.display_name, s.board, s.class_level, s.streak_days, s.weekly_points]),
    );
    downloadCsvFile(`mahagyani_top_toppers_${week}.csv`, csv);
  };

  const handleResetWeek = async () => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const week = currentIstWeekLabel();
    const { error } = await supabase.rpc('reset_weekly_leaderboard', { p_week_label: week });
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
  };

  const targetCount = students.filter(
    (s) => !s.is_banned && (audience === 'ALL' || s.board.toLowerCase().includes(audience.toLowerCase())),
  ).length;

  const handleSendBroadcast = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!broadcastTitle.trim() || !broadcastBody.trim()) return;
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    setSendingBroadcast(true);
    try {
      const { error } = await supabase.from('broadcast_alerts').insert({
        audience_board: audience,
        title: broadcastTitle.trim(),
        body: broadcastBody.trim(),
        sent_count: targetCount,
      });
      if (error) return toast(t('actionError'), 'error');
      setBroadcastTitle('');
      setBroadcastBody('');
      toast(t('broadcastSent'));
      await refreshAll();
    } finally {
      setSendingBroadcast(false);
    }
  };

  const handleSaveSettings = async () => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { error } = await supabase
      .from('admin_config')
      .update({
        exam_countdown_date: examDate,
        duplicate_merge_threshold: mergeThreshold,
        bilingual_default: bilingualDefault,
        maintenance_mode: maintenanceMode,
        updated_at: new Date().toISOString(),
      })
      .eq('id', 1);
    if (error) return toast(t('actionError'), 'error');
    toast(t('settingsSaved'));
    await refreshAll();
  };

  const handleChangePin = async () => {
    if (!supabase) return toast(t('supabaseNotConfigured'), 'error');
    const { data, error } = await supabase.rpc('update_admin_pin', {
      p_current_pin: currentPin,
      p_new_pin: newPin,
    });
    if (error || !data) {
      return toast(t('pinMismatch'), 'error');
    }
    toast(t('pinUpdated'));
    setCurrentPin('');
    setNewPin('');
    setPinModalOpen(false);
  };

  return (
    <div className="space-y-5">
      {/* 3-Column Bento Grid matching mockup */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-3">
        {/* 1. Weekly Leaderboard Control */}
        <section className="bento-card bento-shadow flex flex-col justify-between p-5">
          <div className="space-y-4">
            <div className="flex items-center gap-2">
              <Trophy className="h-5 w-5 text-[#2563EB]" />
              <h2 className="text-base font-bold text-[#0F172A]">{t('leaderboardControl')}</h2>
            </div>

            <div className="rounded-2xl bg-[#F4F7FC] p-3.5">
              <div className="flex items-center gap-2 text-xs font-bold text-[#475569]">
                <Clock className="h-4 w-4 text-[#2563EB]" />
                {t('autoResetLabel')}
              </div>
              <div className="mt-1.5 text-xl font-extrabold text-[#2563EB]">{countdown.label}</div>
            </div>

            <div className="flex items-center justify-between rounded-2xl border border-[#E2E8F0] px-3.5 py-3">
              <div>
                <div className="text-xs font-bold text-[#0F172A]">{t('antiCheatLabel')}</div>
                <div className="text-[11px] font-semibold text-[#10B981]">{t('lockedOn')}</div>
              </div>
              <div className="h-6 w-11 rounded-full bg-[#2563EB] p-0.5">
                <div className="ml-auto h-5 w-5 rounded-full bg-white shadow-xs" />
              </div>
            </div>

            <div className="space-y-2">
              <div className="text-[11px] font-bold tracking-wide text-[#64748B] uppercase">
                {t('exportCsvBtn')}
              </div>
              <div className="grid grid-cols-3 gap-1.5">
                <button
                  type="button"
                  onClick={() => exportTop10Csv('squad')}
                  className="inline-flex items-center justify-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-2 py-2 text-[11px] font-bold text-[#0F172A] hover:border-[#2563EB] hover:text-[#2563EB]"
                >
                  <Download className="h-3 w-3" />
                  {t('categorySquads')}
                </button>
                <button
                  type="button"
                  onClick={() => exportTop10Csv('topper')}
                  className="inline-flex items-center justify-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-2 py-2 text-[11px] font-bold text-[#0F172A] hover:border-[#2563EB] hover:text-[#2563EB]"
                >
                  <Download className="h-3 w-3" />
                  {t('categoryToppers')}
                </button>
                <button
                  type="button"
                  onClick={() => exportTop10Csv('creator')}
                  className="inline-flex items-center justify-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-2 py-2 text-[11px] font-bold text-[#0F172A] hover:border-[#2563EB] hover:text-[#2563EB]"
                >
                  <Download className="h-3 w-3" />
                  {t('categoryCreators')}
                </button>
              </div>
            </div>
          </div>

          <button
            type="button"
            onClick={() => setConfirmReset(true)}
            className="mt-5 flex w-full items-center justify-center gap-2 rounded-xl bg-[#EF4444] py-3 text-sm font-bold text-white shadow-sm transition hover:bg-red-600"
          >
            <RotateCcw className="h-4 w-4" />
            {t('resetWeekBtn')}
          </button>
        </section>

        {/* 2. Targeted Exam Broadcast (Electric Royal Blue card matching mockup!) */}
        <section className="royal-gradient flex flex-col justify-between rounded-[20px] p-5 text-white shadow-md">
          <form onSubmit={(e) => void handleSendBroadcast(e)} className="flex h-full flex-col justify-between space-y-4">
            <div className="space-y-3">
              <div className="flex items-center gap-2">
                <Megaphone className="h-5 w-5" />
                <h2 className="text-base font-bold">{t('broadcastTitle')}</h2>
              </div>

              <div className="flex flex-wrap gap-1.5">
                {['ALL', 'BSEB 12th', 'BSEB 10th', 'UP Board', 'CBSE'].map((aud) => (
                  <button
                    key={aud}
                    type="button"
                    onClick={() => setAudience(aud)}
                    className={`rounded-full px-3 py-1 text-[11px] font-bold transition ${
                      audience === aud ? 'bg-white text-[#2563EB]' : 'bg-white/20 text-white hover:bg-white/30'
                    }`}
                  >
                    {aud === 'ALL' ? t('audienceAll') : aud}
                  </button>
                ))}
              </div>

              <input
                type="text"
                required
                value={broadcastTitle}
                onChange={(e) => setBroadcastTitle(e.target.value)}
                placeholder={t('broadcastTitleInput')}
                className="w-full rounded-xl border border-white/25 bg-white px-3.5 py-2.5 text-sm font-semibold text-[#0F172A] placeholder:text-[#94A3B8] focus:outline-none"
              />

              <textarea
                rows={3}
                required
                value={broadcastBody}
                onChange={(e) => setBroadcastBody(e.target.value)}
                placeholder={t('broadcastBodyInput')}
                className="w-full rounded-xl border border-white/25 bg-white px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#94A3B8] focus:outline-none"
              />

              <div className="flex items-center gap-2 rounded-xl bg-white/15 px-3 py-2 text-xs font-semibold text-blue-50">
                <Users className="h-4 w-4 shrink-0" />
                <span>
                  {lang === 'hi'
                    ? `चयनित बोर्ड में ${targetCount} छात्र लक्षित`
                    : `Targeting ${targetCount} students across selected board`}
                </span>
              </div>
            </div>

            <button
              type="submit"
              disabled={sendingBroadcast}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-white py-3 text-sm font-extrabold text-[#2563EB] shadow-sm transition hover:bg-blue-50 disabled:opacity-60"
            >
              <Send className="h-4 w-4" />
              {t('sendPushBtn')} ({targetCount})
            </button>
          </form>
        </section>

        {/* 3. Global App Settings */}
        <section className="bento-card bento-shadow flex flex-col justify-between p-5">
          <div className="space-y-4">
            <div className="flex items-center gap-2">
              <Settings className="h-5 w-5 text-[#2563EB]" />
              <h2 className="text-base font-bold text-[#0F172A]">{t('globalSettingsTitle')}</h2>
            </div>

            <div>
              <label className="text-xs font-bold text-[#475569]">{t('examCountdownLabel')}</label>
              <input
                type="date"
                value={examDate}
                onChange={(e) => setExamDate(e.target.value)}
                className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] px-3 py-2 text-sm font-bold text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
              />
            </div>

            <div className="flex items-center justify-between rounded-xl bg-[#F8FAFC] px-3.5 py-2.5">
              <span className="text-xs font-bold text-[#0F172A]">{t('adminPinLockLabel')}</span>
              <button
                type="button"
                onClick={() => setPinModalOpen(true)}
                className="rounded-lg border border-[#DBEAFE] bg-[#EEF3FF] px-3 py-1 text-xs font-bold text-[#2563EB] hover:bg-[#DBEAFE]"
              >
                {t('changePinBtn')}
              </button>
            </div>

            <div>
              <div className="flex items-center justify-between text-xs font-bold">
                <span className="text-[#475569]">{t('mergeThresholdLabel')}</span>
                <span className="rounded-full bg-[#EEF3FF] px-2 py-0.5 text-[#2563EB]">{mergeThreshold}%</span>
              </div>
              <input
                type="range"
                min={65}
                max={98}
                value={mergeThreshold}
                onChange={(e) => setMergeThreshold(Number(e.target.value))}
                className="mt-2 w-full accent-[#2563EB]"
              />
            </div>

            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-[#0F172A]">{t('bilingualDefaultLabel')}</span>
              <button
                type="button"
                onClick={() => setBilingualDefault(bilingualDefault === 'en' ? 'hi' : 'en')}
                className="rounded-full border border-[#DBEAFE] bg-[#EEF3FF] px-3 py-1 text-xs font-bold text-[#2563EB]"
              >
                {bilingualDefault === 'en' ? 'EN' : 'हिं'}
              </button>
            </div>

            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-[#0F172A]">{t('maintenanceModeLabel')}</span>
              <button
                type="button"
                onClick={() => setMaintenanceMode(!maintenanceMode)}
                className={`h-6 w-11 rounded-full p-0.5 transition ${
                  maintenanceMode ? 'bg-[#EF4444]' : 'bg-slate-300'
                }`}
              >
                <div
                  className={`h-5 w-5 rounded-full bg-white shadow-xs transition ${
                    maintenanceMode ? 'translate-x-5' : 'translate-x-0'
                  }`}
                />
              </button>
            </div>

            <div className="text-[11px] font-medium text-[#94A3B8]">
              {t('appVersionLabel')}: {config?.app_version ?? 'v1.0.0'} • {t('copyright')}
            </div>
          </div>

          <button
            type="button"
            onClick={() => void handleSaveSettings()}
            className="royal-gradient mt-4 w-full rounded-xl py-3 text-sm font-bold text-white shadow-sm hover:opacity-95"
          >
            {t('saveSettingsBtn')}
          </button>
        </section>
      </div>

      {/* Bottom Row: Recent Broadcasts & Archived Snapshots */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <section className="bento-card bento-shadow p-5">
          <h3 className="text-sm font-bold text-[#0F172A]">{t('recentBroadcasts')}</h3>
          {broadcasts.length === 0 ? (
            <p className="mt-4 text-xs font-medium text-[#64748B]">{t('noBroadcasts')}</p>
          ) : (
            <div className="mt-3 space-y-2.5">
              {broadcasts.slice(0, 5).map((b) => (
                <div key={b.id} className="rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] p-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-bold text-[#0F172A]">{b.title}</span>
                    <span className="rounded-full bg-[#EEF3FF] px-2 py-0.5 text-[10px] font-bold text-[#2563EB]">
                      {b.audience_board}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-[#64748B]">{b.body}</p>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="bento-card bento-shadow p-5">
          <h3 className="text-sm font-bold text-[#0F172A]">{t('snapshotsTitle')}</h3>
          {snapshots.length === 0 ? (
            <p className="mt-4 text-xs font-medium text-[#64748B]">{t('noSnapshots')}</p>
          ) : (
            <div className="mt-3 space-y-2">
              {snapshots.slice(0, 6).map((sn) => (
                <div key={sn.id} className="flex items-center justify-between rounded-xl bg-[#F8FAFC] px-3 py-2 text-xs">
                  <span className="font-bold text-[#0F172A]">
                    {sn.week_label} • {sn.category.toUpperCase()}
                  </span>
                  <span className="font-semibold text-[#64748B]">{sn.winners?.length ?? 0} winners</span>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>

      {/* Change Admin PIN Modal */}
      {pinModalOpen && (
        <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/40 p-4 backdrop-blur-xs sm:items-center">
          <div className="bento-card bento-shadow w-full max-w-sm p-6">
            <h3 className="text-base font-bold text-[#0F172A]">{t('changePinBtn')}</h3>
            <div className="mt-4 space-y-3">
              <div>
                <label className="text-xs font-bold text-[#475569]">{t('currentPinLabel')}</label>
                <input
                  type="password"
                  maxLength={4}
                  value={currentPin}
                  onChange={(e) => setCurrentPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
                  className="mt-1 w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-center text-lg font-bold tracking-[0.5em]"
                />
              </div>
              <div>
                <label className="text-xs font-bold text-[#475569]">{t('newPinLabel')}</label>
                <input
                  type="password"
                  maxLength={4}
                  value={newPin}
                  onChange={(e) => setNewPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
                  className="mt-1 w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-center text-lg font-bold tracking-[0.5em]"
                />
              </div>
            </div>
            <div className="mt-5 flex gap-3">
              <button
                type="button"
                onClick={() => setPinModalOpen(false)}
                className="flex-1 rounded-xl border border-[#E2E8F0] py-2.5 text-sm font-semibold text-[#475569]"
              >
                {t('cancelBtn')}
              </button>
              <button
                type="button"
                disabled={currentPin.length !== 4 || newPin.length !== 4}
                onClick={() => void handleChangePin()}
                className="royal-gradient flex-1 rounded-xl py-2.5 text-sm font-bold text-white disabled:opacity-50"
              >
                {t('saveSettingsBtn')}
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={confirmReset}
        title={t('confirmResetWeekTitle')}
        body={t('confirmResetWeekBody')}
        confirmLabel={t('resetWeekBtn')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={handleResetWeek}
        onClose={() => setConfirmReset(false)}
      />
    </div>
  );
}
