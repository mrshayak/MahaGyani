import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { translations, type TranslationKey } from '../i18n/translations.ts';
import { isSupabaseConfigured, supabase } from '../lib/supabase.ts';
import type {
  AdminConfig,
  BroadcastAlertRow,
  CachedTestRow,
  Lang,
  LeaderboardSnapshotRow,
  SquadRow,
  StudentRow,
} from '../types/admin.ts';

interface ToastItem {
  id: number;
  message: string;
  tone: 'success' | 'error' | 'info';
}

interface AdminContextValue {
  lang: Lang;
  setLang: (l: Lang) => void;
  toggleLang: () => void;
  t: (k: TranslationKey) => string;
  searchQuery: string;
  setSearchQuery: (q: string) => void;
  isUnlocked: boolean;
  unlockSession: () => void;
  lockSession: () => Promise<void>;
  toast: (message: string, tone?: 'success' | 'error' | 'info') => void;
  isLoading: boolean;
  refreshAll: () => Promise<void>;

  students: StudentRow[];
  tests: CachedTestRow[];
  squads: SquadRow[];
  broadcasts: BroadcastAlertRow[];
  snapshots: LeaderboardSnapshotRow[];
  config: AdminConfig | null;
}

const SESSION_KEY = 'mahagyani_admin_session_v1';
const AdminContext = createContext<AdminContextValue | null>(null);

export function AdminProvider({ children }: { children: ReactNode }) {
  const [lang, setLangState] = useState<Lang>(() => {
    const saved = localStorage.getItem('mm_admin_lang');
    return saved === 'hi' ? 'hi' : 'en';
  });
  const [searchQuery, setSearchQuery] = useState('');
  const [isUnlocked, setIsUnlocked] = useState<boolean>(() => {
    return sessionStorage.getItem(SESSION_KEY) === 'active';
  });
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const [isLoading, setIsLoading] = useState(false);

  const [students, setStudents] = useState<StudentRow[]>([]);
  const [tests, setTests] = useState<CachedTestRow[]>([]);
  const [squads, setSquads] = useState<SquadRow[]>([]);
  const [broadcasts, setBroadcasts] = useState<BroadcastAlertRow[]>([]);
  const [snapshots, setSnapshots] = useState<LeaderboardSnapshotRow[]>([]);
  const [config, setConfig] = useState<AdminConfig | null>(null);

  const setLang = useCallback((l: Lang) => {
    setLangState(l);
    localStorage.setItem('mm_admin_lang', l);
  }, []);

  const toggleLang = useCallback(() => {
    setLang(lang === 'en' ? 'hi' : 'en');
  }, [lang, setLang]);

  const t = useCallback((k: TranslationKey) => translations[lang][k], [lang]);

  const toast = useCallback((message: string, tone: 'success' | 'error' | 'info' = 'success') => {
    const id = Date.now() + Math.random();
    setToasts((prev) => [...prev, { id, message, tone }]);
    window.setTimeout(() => {
      setToasts((prev) => prev.filter((item) => item.id !== id));
    }, 3200);
  }, []);

  const unlockSession = useCallback(() => {
    sessionStorage.setItem(SESSION_KEY, 'active');
    setIsUnlocked(true);
  }, []);

  const lockSession = useCallback(async () => {
    sessionStorage.removeItem(SESSION_KEY);
    setIsUnlocked(false);
    if (supabase) {
      await supabase.auth.signOut().catch(() => {});
    }
  }, []);

  const refreshAll = useCallback(async () => {
    if (!supabase || !isSupabaseConfigured) {
      setStudents([]);
      setTests([]);
      setSquads([]);
      setBroadcasts([]);
      setSnapshots([]);
      setConfig(null);
      return;
    }

    setIsLoading(true);
    try {
      const [sRes, tRes, qRes, bRes, nRes, cRes] = await Promise.all([
        supabase.from('students').select('*').order('weekly_points', { ascending: false }),
        supabase.from('cached_tests').select('*').order('created_at', { ascending: false }),
        supabase.from('squads').select('*').eq('is_disbanded', false).order('weekly_points', { ascending: false }),
        supabase.from('broadcast_alerts').select('*').order('created_at', { ascending: false }).limit(20),
        supabase.from('weekly_leaderboard_snapshots').select('*').order('created_at', { ascending: false }).limit(30),
        supabase.from('admin_config').select('*').eq('id', 1).maybeSingle(),
      ]);

      if (!sRes.error && sRes.data) setStudents(sRes.data as StudentRow[]);
      if (!tRes.error && tRes.data) setTests(tRes.data as CachedTestRow[]);
      if (!qRes.error && qRes.data) setSquads(qRes.data as SquadRow[]);
      if (!bRes.error && bRes.data) setBroadcasts(bRes.data as BroadcastAlertRow[]);
      if (!nRes.error && nRes.data) setSnapshots(nRes.data as LeaderboardSnapshotRow[]);
      if (!cRes.error && cRes.data) {
        setConfig(cRes.data as AdminConfig);
      }
    } catch {
      toast(translations[lang].actionError, 'error');
    } finally {
      setIsLoading(false);
    }
  }, [lang, toast]);

  useEffect(() => {
    if (isUnlocked) {
      void refreshAll();
    }
  }, [isUnlocked, refreshAll]);

  const value = useMemo<AdminContextValue>(
    () => ({
      lang,
      setLang,
      toggleLang,
      t,
      searchQuery,
      setSearchQuery,
      isUnlocked,
      unlockSession,
      lockSession,
      toast,
      isLoading,
      refreshAll,
      students,
      tests,
      squads,
      broadcasts,
      snapshots,
      config,
    }),
    [
      lang,
      setLang,
      toggleLang,
      t,
      searchQuery,
      isUnlocked,
      unlockSession,
      lockSession,
      toast,
      isLoading,
      refreshAll,
      students,
      tests,
      squads,
      broadcasts,
      snapshots,
      config,
    ],
  );

  return (
    <AdminContext.Provider value={value}>
      {children}
      {/* Toast Stack */}
      <div className="pointer-events-none fixed right-4 bottom-24 z-50 flex flex-col gap-2 lg:bottom-6">
        {toasts.map((item) => (
          <div
            key={item.id}
            className={`pointer-events-auto rounded-2xl border px-4 py-3 text-sm font-semibold shadow-lg transition ${
              item.tone === 'error'
                ? 'border-red-200 bg-red-50 text-[#EF4444]'
                : item.tone === 'info'
                  ? 'border-[#DBEAFE] bg-[#EEF3FF] text-[#2563EB]'
                  : 'border-emerald-200 bg-emerald-50 text-[#059669]'
            }`}
          >
            {item.message}
          </div>
        ))}
      </div>
    </AdminContext.Provider>
  );
}

export function useAdmin(): AdminContextValue {
  const ctx = useContext(AdminContext);
  if (!ctx) throw new Error('useAdmin must be used inside AdminProvider');
  return ctx;
}
