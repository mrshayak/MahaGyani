import {
  ArrowLeft,
  CheckCircle2,
  ExternalLink,
  Flame,
  Merge,
  Pencil,
  Tag,
  Trash2,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { ConfirmModal } from '../components/ConfirmModal.tsx';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { supabase } from '../lib/supabase.ts';
import type { CachedTestRow, QuestionRow } from '../types/admin.ts';
import { buildYouTubeTimestampUrl } from '../utils/calculations.ts';

export function QuestionEditorPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { t, tests, refreshAll, toast } = useAdmin();

  const [test, setTest] = useState<CachedTestRow | null>(() => tests.find((x) => x.id === id) ?? null);
  const [questions, setQuestions] = useState<QuestionRow[]>([]);
  const [loading, setLoading] = useState(false);

  // Inline editor state
  const [editing, setEditing] = useState<QuestionRow | null>(null);
  const [editText, setEditText] = useState('');
  const [editOptions, setEditOptions] = useState<string[]>(['', '', '', '']);
  const [editCorrect, setEditCorrect] = useState('A');
  const [editModelAns, setEditModelAns] = useState('');

  // Merge duplicate & delete confirm state
  const [mergeSource, setMergeSource] = useState<QuestionRow | null>(null);
  const [mergeTargetId, setMergeTargetId] = useState('');
  const [deletingQ, setDeletingQ] = useState<QuestionRow | null>(null);

  const loadData = useCallback(async () => {
    if (!id || !supabase) return;
    setLoading(true);
    try {
      const [{ data: testData }, { data: qData }] = await Promise.all([
        supabase.from('cached_tests').select('*').eq('id', id).maybeSingle(),
        supabase.from('cached_test_questions').select('*').eq('test_id', id).order('order_index', { ascending: true }),
      ]);
      if (testData) setTest(testData as CachedTestRow);
      if (qData) setQuestions(qData as QuestionRow[]);
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const openEditor = (q: QuestionRow) => {
    setEditing(q);
    setEditText(q.question_text);
    const padded = [...(q.options ?? [])];
    while (padded.length < 4) padded.push('');
    setEditOptions(padded.slice(0, 4));
    setEditCorrect(q.correct_option || 'A');
    setEditModelAns(q.model_answer || '');
  };

  const handleSaveQuestion = async () => {
    if (!editing || !supabase) return;
    const cleanOpts = editing.type === 'objective' ? editOptions.map((o) => o.trim()).filter(Boolean) : [];
    const { error } = await supabase
      .from('cached_test_questions')
      .update({
        question_text: editText.trim(),
        options: cleanOpts,
        correct_option: editing.type === 'objective' ? editCorrect : '',
        model_answer: editModelAns.trim(),
        updated_at: new Date().toISOString(),
      })
      .eq('id', editing.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    setEditing(null);
    await loadData();
  };

  const handleDeleteQuestion = async (q: QuestionRow) => {
    if (!supabase || !test) return;
    const { error } = await supabase.from('cached_test_questions').delete().eq('id', q.id);
    if (error) return toast(t('actionError'), 'error');
    const nextCount = Math.max(0, questions.length - 1);
    const objCount = questions.filter((x) => x.id !== q.id && x.type === 'objective').length;
    const subjCount = questions.filter((x) => x.id !== q.id && x.type === 'subjective').length;
    await supabase
      .from('cached_tests')
      .update({ unique_count: nextCount, obj_count: objCount, subj_count: subjCount })
      .eq('id', test.id);
    toast(t('actionSuccess'));
    await loadData();
    await refreshAll();
  };

  const handleMergeDuplicate = async () => {
    if (!supabase || !test || !mergeSource || !mergeTargetId) return;
    const target = questions.find((q) => q.id === mergeTargetId);
    if (!target) return;

    const mergedTimestamps = Array.from(new Set([...(target.timestamps ?? []), ...(mergeSource.timestamps ?? [])]));
    const nextRepeat = (target.repeat_count ?? 1) + (mergeSource.repeat_count ?? 1);

    const { error: upErr } = await supabase
      .from('cached_test_questions')
      .update({ repeat_count: nextRepeat, timestamps: mergedTimestamps })
      .eq('id', target.id);
    if (upErr) return toast(t('actionError'), 'error');

    await supabase.from('cached_test_questions').delete().eq('id', mergeSource.id);
    await supabase
      .from('cached_tests')
      .update({
        unique_count: Math.max(0, questions.length - 1),
        duplicates_merged: (test.duplicates_merged ?? 0) + 1,
      })
      .eq('id', test.id);

    toast(t('actionSuccess'));
    setMergeSource(null);
    setMergeTargetId('');
    await loadData();
    await refreshAll();
  };

  const handleSaveAndVerify = async () => {
    if (!supabase || !test) return;
    const objCount = questions.filter((x) => x.type === 'objective').length;
    const subjCount = questions.filter((x) => x.type === 'subjective').length;
    const { error } = await supabase
      .from('cached_tests')
      .update({
        is_verified: true,
        moderation_status: 'verified',
        unique_count: questions.length,
        obj_count: objCount,
        subj_count: subjCount,
        updated_at: new Date().toISOString(),
      })
      .eq('id', test.id);
    if (error) return toast(t('actionError'), 'error');
    toast(t('actionSuccess'));
    await refreshAll();
    navigate('/admin/moderation');
  };

  const objCount = questions.filter((q) => q.type === 'objective').length;
  const subjCount = questions.filter((q) => q.type === 'subjective').length;

  return (
    <div className="space-y-4">
      <button
        type="button"
        onClick={() => navigate('/admin/moderation')}
        className="inline-flex items-center gap-1.5 text-xs font-bold text-[#2563EB] hover:underline"
      >
        <ArrowLeft className="h-4 w-4" />
        {t('backToModeration')}
      </button>

      {/* Stats Summary Banner */}
      <div className="bento-card bento-shadow flex flex-col gap-4 p-5 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 text-sm font-bold text-[#0F172A]">
            <Tag className="h-4 w-4 text-[#2563EB]" />
            <span>{test?.title ?? t('loading')}</span>
          </div>
          <div className="mt-2 flex flex-wrap items-center gap-2 text-xs font-semibold">
            <span className="rounded-full bg-emerald-50 px-3 py-1 font-bold text-[#059669]">
              {test?.raw_count ?? 0} {t('rawLabel')} → {questions.length} {t('uniqueLabel')}
            </span>
            <span className="rounded-full bg-[#EEF3FF] px-3 py-1 text-[#2563EB]">
              {objCount} {t('objLabel')} • {subjCount} {t('subjLabel')}
            </span>
            <span className="rounded-full bg-amber-50 px-3 py-1 text-[#B45309]">
              {test?.duplicates_merged ?? 0} {t('mergedLabel')}
            </span>
          </div>
        </div>
        <button
          type="button"
          onClick={() => void handleSaveAndVerify()}
          className="royal-gradient inline-flex shrink-0 items-center justify-center gap-1.5 rounded-xl px-5 py-2.5 text-sm font-bold text-white shadow-sm transition hover:opacity-95"
        >
          <CheckCircle2 className="h-4 w-4" />
          {t('saveAndVerify')}
        </button>
      </div>

      {/* Unlimited Question List (No 100-Q cap!) */}
      <div className="bento-card bento-shadow overflow-hidden">
        <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-3.5">
          <h2 className="text-sm font-bold text-[#0F172A]">{t('editorTitle')}</h2>
          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-bold text-[#475569]">
            {questions.length} Qs
          </span>
        </div>

        {loading ? (
          <div className="py-12 text-center text-sm font-semibold text-[#64748B]">{t('loading')}</div>
        ) : questions.length === 0 ? (
          <div className="py-12 text-center text-sm font-semibold text-[#64748B]">{t('noQuestionsInTest')}</div>
        ) : (
          <div className="divide-y divide-[#E2E8F0]">
            {questions.map((q, idx) => (
              <div key={q.id} className="p-4 transition hover:bg-[#F8FAFC] lg:px-5">
                <div className="flex flex-col gap-3 lg:flex-row lg:items-start lg:justify-between">
                  <div className="min-w-0 flex-1 space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-bold text-[#0F172A]">
                        Q{idx + 1}. {q.question_text}
                      </span>
                      {(q.repeat_count ?? 1) >= 2 && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-[11px] font-bold text-[#B45309]">
                          <Flame className="h-3 w-3 text-[#F59E0B]" />
                          {q.repeat_count}x {t('repeatedBadge')}
                        </span>
                      )}
                    </div>

                    <div className="flex flex-wrap items-center gap-2 text-xs">
                      {(q.timestamps ?? []).map((ts) => {
                        const url = buildYouTubeTimestampUrl(test?.video_id, ts);
                        return url ? (
                          <a
                            key={ts}
                            href={url}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-0.5 font-semibold text-[#475569] hover:bg-[#EEF3FF] hover:text-[#2563EB]"
                          >
                            {ts}
                            <ExternalLink className="h-3 w-3" />
                          </a>
                        ) : (
                          <span key={ts} className="rounded-full bg-slate-100 px-2.5 py-0.5 font-semibold text-[#475569]">
                            {ts}
                          </span>
                        );
                      })}

                      {q.type === 'objective' ? (
                        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 font-bold text-[#059669]">
                          {q.correct_option}.{' '}
                          {q.options?.[Math.max(0, (q.correct_option?.charCodeAt(0) ?? 65) - 65)] ?? ''} ✓
                        </span>
                      ) : (
                        <span className="rounded-full bg-[#EEF3FF] px-2.5 py-0.5 font-semibold text-[#2563EB]">
                          {t('subjLabel')}
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="flex shrink-0 flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() => openEditor(q)}
                      className="inline-flex items-center gap-1 rounded-xl border border-[#E2E8F0] bg-white px-3 py-1.5 text-xs font-bold text-[#0F172A] hover:border-[#2563EB] hover:text-[#2563EB]"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                      {q.type === 'subjective' ? t('editAnswerBtn') : t('editBtn')}
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setMergeSource(q);
                        setMergeTargetId('');
                      }}
                      className="inline-flex items-center gap-1 rounded-xl bg-amber-50 px-3 py-1.5 text-xs font-bold text-[#B45309] hover:bg-amber-100"
                    >
                      <Merge className="h-3.5 w-3.5" />
                      {t('mergeDuplicateBtn')}
                    </button>
                    <button
                      type="button"
                      onClick={() => setDeletingQ(q)}
                      className="inline-flex items-center gap-1 rounded-xl bg-red-50 px-3 py-1.5 text-xs font-bold text-[#EF4444] hover:bg-[#EF4444] hover:text-white"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                      {t('deleteBtn')}
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Inline Question Edit Modal / Bottom Sheet */}
      {editing && (
        <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/40 p-4 backdrop-blur-xs sm:items-center">
          <div className="bento-card bento-shadow max-h-[90vh] w-full max-w-lg overflow-y-auto p-6">
            <h3 className="text-base font-bold text-[#0F172A]">{t('editBtn')}</h3>
            <div className="mt-4 space-y-3">
              <div>
                <label className="text-xs font-bold text-[#475569]">{t('questionTextLabel')}</label>
                <textarea
                  rows={3}
                  value={editText}
                  onChange={(e) => setEditText(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#E2E8F0] p-3 text-sm focus:border-[#2563EB] focus:outline-none"
                />
              </div>

              {editing.type === 'objective' ? (
                <>
                  <div className="space-y-2">
                    <label className="text-xs font-bold text-[#475569]">{t('optionsLabel')}</label>
                    {['A', 'B', 'C', 'D'].map((letter, oi) => (
                      <div key={letter} className="flex items-center gap-2">
                        <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#EEF3FF] text-xs font-bold text-[#2563EB]">
                          {letter}
                        </span>
                        <input
                          value={editOptions[oi] ?? ''}
                          onChange={(e) => {
                            const next = [...editOptions];
                            next[oi] = e.target.value;
                            setEditOptions(next);
                          }}
                          className="flex-1 rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm focus:border-[#2563EB] focus:outline-none"
                        />
                      </div>
                    ))}
                  </div>
                  <div>
                    <label className="text-xs font-bold text-[#475569]">{t('correctOptionLabel')}</label>
                    <select
                      value={editCorrect}
                      onChange={(e) => setEditCorrect(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm font-bold focus:border-[#2563EB] focus:outline-none"
                    >
                      {['A', 'B', 'C', 'D'].map((l) => (
                        <option key={l} value={l}>
                          {l}
                        </option>
                      ))}
                    </select>
                  </div>
                </>
              ) : (
                <div>
                  <label className="text-xs font-bold text-[#475569]">{t('modelAnswerLabel')}</label>
                  <textarea
                    rows={4}
                    value={editModelAns}
                    onChange={(e) => setEditModelAns(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#E2E8F0] p-3 text-sm focus:border-[#2563EB] focus:outline-none"
                  />
                </div>
              )}
            </div>
            <div className="mt-5 flex gap-3">
              <button
                type="button"
                onClick={() => setEditing(null)}
                className="flex-1 rounded-xl border border-[#E2E8F0] py-2.5 text-sm font-semibold text-[#475569]"
              >
                {t('cancelBtn')}
              </button>
              <button
                type="button"
                onClick={() => void handleSaveQuestion()}
                className="royal-gradient flex-1 rounded-xl py-2.5 text-sm font-bold text-white"
              >
                {t('saveFixBtn')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Manual Merge Duplicate Modal */}
      {mergeSource && (
        <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/40 p-4 backdrop-blur-xs sm:items-center">
          <div className="bento-card bento-shadow w-full max-w-lg p-6">
            <h3 className="text-base font-bold text-[#0F172A]">{t('confirmMergeTitle')}</h3>
            <p className="mt-1 text-xs text-[#64748B]">{t('confirmMergeBody')}</p>
            <div className="mt-4">
              <label className="text-xs font-bold text-[#475569]">{t('selectTargetMerge')}</label>
              <select
                value={mergeTargetId}
                onChange={(e) => setMergeTargetId(e.target.value)}
                className="mt-1 w-full rounded-xl border border-[#E2E8F0] px-3 py-2.5 text-sm focus:border-[#2563EB] focus:outline-none"
              >
                <option value="">—</option>
                {questions
                  .filter((q) => q.id !== mergeSource.id)
                  .map((q, idx) => (
                    <option key={q.id} value={q.id}>
                      Q{idx + 1}. {q.question_text.slice(0, 75)}
                    </option>
                  ))}
              </select>
            </div>
            <div className="mt-5 flex gap-3">
              <button
                type="button"
                onClick={() => setMergeSource(null)}
                className="flex-1 rounded-xl border border-[#E2E8F0] py-2.5 text-sm font-semibold text-[#475569]"
              >
                {t('cancelBtn')}
              </button>
              <button
                type="button"
                disabled={!mergeTargetId}
                onClick={() => void handleMergeDuplicate()}
                className="royal-gradient flex-1 rounded-xl py-2.5 text-sm font-bold text-white disabled:opacity-50"
              >
                {t('mergeDuplicateBtn')}
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(deletingQ)}
        title={t('confirmDeleteQTitle')}
        body={t('confirmDeleteQBody')}
        confirmLabel={t('deleteBtn')}
        cancelLabel={t('cancelBtn')}
        tapTwiceHint={t('emptyActionTapTwice')}
        onConfirm={() => (deletingQ ? handleDeleteQuestion(deletingQ) : Promise.resolve())}
        onClose={() => setDeletingQ(null)}
      />
    </div>
  );
}
