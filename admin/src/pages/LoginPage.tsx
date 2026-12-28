import { Delete, Lock, ShieldCheck, Zap } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { isSupabaseConfigured, supabase } from '../lib/supabase.ts';

const MAX_LOCAL_ATTEMPTS = 5;
const LOCK_KEY = 'mm_admin_pin_lock_until';
const FAIL_KEY = 'mm_admin_pin_fails';

export function LoginPage() {
  const { t, lang, toggleLang, unlockSession, toast } = useAdmin();
  const navigate = useNavigate();

  const [mode, setMode] = useState<'pin' | 'email'>('pin');
  const [pin, setPin] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [lockedUntil, setLockedUntil] = useState<number>(() => {
    const saved = Number(localStorage.getItem(LOCK_KEY) || 0);
    return saved > Date.now() ? saved : 0;
  });

  // Supabase email login
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  useEffect(() => {
    if (!lockedUntil) return;
    const timer = window.setInterval(() => {
      if (Date.now() >= lockedUntil) {
        setLockedUntil(0);
        localStorage.removeItem(LOCK_KEY);
        localStorage.removeItem(FAIL_KEY);
        setError('');
      }
    }, 1000);
    return () => window.clearInterval(timer);
  }, [lockedUntil]);

  const isLocked = lockedUntil > Date.now();
  const lockMinutesLeft = isLocked ? Math.ceil((lockedUntil - Date.now()) / 60_000) : 0;

  const verifyPin = async (candidate: string) => {
    if (candidate.length !== 4 || isLocked || busy) return;
    setBusy(true);
    setError('');

    try {
      if (supabase && isSupabaseConfigured) {
        const { data, error: rpcErr } = await supabase.rpc('verify_admin_pin', { p_pin: candidate });
        if (rpcErr) {
          setError(`${rpcErr.message}`);
          setPin('');
          return;
        }
        const row = Array.isArray(data) ? data[0] : data;
        if (row?.ok) {
          localStorage.removeItem(FAIL_KEY);
          localStorage.removeItem(LOCK_KEY);
          unlockSession();
          navigate('/admin/dashboard', { replace: true });
          return;
        }
        if (row?.locked) {
          const until = row.locked_until ? new Date(row.locked_until).getTime() : Date.now() + 15 * 60_000;
          setLockedUntil(until);
          localStorage.setItem(LOCK_KEY, String(until));
          setError(t('pinLocked'));
          setPin('');
          return;
        }
        const left = Number(row?.attempts_left ?? 0);
        setError(`${t('pinWrong')} (${left} ${t('pinAttemptsLeft')})`);
        setPin('');
        return;
      }

      // Unconfigured local mode notice — still enforces lockout against initial setup PIN
      const fails = Number(localStorage.getItem(FAIL_KEY) || 0) + 1;
      if (fails >= MAX_LOCAL_ATTEMPTS) {
        const until = Date.now() + 15 * 60_000;
        localStorage.setItem(LOCK_KEY, String(until));
        setLockedUntil(until);
        setError(t('pinLocked'));
        setPin('');
        return;
      }
      localStorage.setItem(FAIL_KEY, String(fails));
      setError(`${t('supabaseNotConfigured')} (${MAX_LOCAL_ATTEMPTS - fails} ${t('pinAttemptsLeft')})`);
      setPin('');
    } finally {
      setBusy(false);
    }
  };

  const handleDigit = (d: string) => {
    if (isLocked || busy || pin.length >= 4) return;
    const next = pin + d;
    setPin(next);
    setError('');
    if (next.length === 4) {
      void verifyPin(next);
    }
  };

  const handleBackspace = () => {
    if (busy) return;
    setPin((prev) => prev.slice(0, -1));
  };

  const handleEmailSignIn = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!supabase || !isSupabaseConfigured) {
      toast(t('supabaseNotConfigured'), 'error');
      return;
    }
    setBusy(true);
    setError('');
    try {
      const { error: authErr } = await supabase.auth.signInWithPassword({ email, password });
      if (authErr) {
        setError(authErr.message);
        return;
      }
      const { data: isAdmin, error: roleErr } = await supabase.rpc('is_admin_user');
      if (roleErr) {
        await supabase.auth.signOut();
        setError(`SQL Setup needed: ${roleErr.message}`);
        return;
      }
      if (!isAdmin) {
        await supabase.auth.signOut();
        setError(
          lang === 'hi'
            ? 'इस खाते को admin_roles में जोड़ें (supabase/FIX_AND_SETUP_ADMIN.sql चलाएँ)।'
            : 'Account signed in, but missing in public.admin_roles. Run supabase/FIX_AND_SETUP_ADMIN.sql in Supabase SQL Editor.',
        );
        return;
      }
      unlockSession();
      navigate('/admin/dashboard', { replace: true });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-[#F4F7FC] px-4 py-10">
      {/* Top Language Toggle */}
      <div className="fixed top-5 right-5">
        <button
          type="button"
          onClick={toggleLang}
          className="flex items-center gap-1 rounded-full border border-[#DBEAFE] bg-white p-0.5 text-xs font-bold shadow-xs"
        >
          <span className={`rounded-full px-3 py-1 ${lang === 'en' ? 'bg-[#2563EB] text-white' : 'text-[#2563EB]'}`}>
            EN
          </span>
          <span className={`rounded-full px-3 py-1 ${lang === 'hi' ? 'bg-[#2563EB] text-white' : 'text-[#2563EB]'}`}>
            हिं
          </span>
        </button>
      </div>

      <div className="bento-card bento-shadow w-full max-w-[390px] p-7">
        {/* Brand Badge */}
        <div className="flex flex-col items-center text-center">
          <div className="royal-gradient flex h-14 w-14 items-center justify-center rounded-2xl text-white shadow-md">
            <Lock className="h-6 w-6" />
          </div>
          <div className="mt-4 flex items-center gap-1.5 text-xs font-bold tracking-wide text-[#2563EB] uppercase">
            <Zap className="h-3.5 w-3.5" fill="currentColor" />
            {t('brand')} • {t('subtitle')}
          </div>
          <h1 className="mt-1.5 text-xl font-extrabold text-[#0F172A]">{t('pinGateTitle')}</h1>
          <p className="mt-1 text-xs text-[#64748B]">{t('pinGateSubtitle')}</p>
        </div>

        {mode === 'pin' ? (
          <div className="mt-6">
            {/* 4 PIN Indicator Dots */}
            <div className="flex justify-center gap-4">
              {[0, 1, 2, 3].map((i) => {
                const filled = i < pin.length;
                return (
                  <div
                    key={i}
                    className={`h-4 w-4 rounded-full border-2 transition-all ${
                      filled
                        ? 'scale-110 border-[#2563EB] bg-[#2563EB]'
                        : 'border-[#CBD5E1] bg-white'
                    }`}
                  />
                );
              })}
            </div>

            {error && (
              <div className="mt-4 rounded-xl bg-red-50 px-3 py-2 text-center text-xs font-semibold text-[#EF4444]">
                {isLocked ? `${t('pinLocked')} (${lockMinutesLeft}m)` : error}
              </div>
            )}

            {/* Tactile Numeric Keypad */}
            <div className="mt-6 grid grid-cols-3 gap-3">
              {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map((digit) => (
                <button
                  key={digit}
                  type="button"
                  disabled={isLocked || busy}
                  onClick={() => handleDigit(digit)}
                  className="flex h-14 items-center justify-center rounded-2xl border border-[#E2E8F0] bg-[#F8FAFC] text-xl font-bold text-[#0F172A] transition active:scale-95 hover:border-[#2563EB] hover:bg-[#EEF3FF] hover:text-[#2563EB] disabled:opacity-40"
                >
                  {digit}
                </button>
              ))}
              <div />
              <button
                type="button"
                disabled={isLocked || busy}
                onClick={() => handleDigit('0')}
                className="flex h-14 items-center justify-center rounded-2xl border border-[#E2E8F0] bg-[#F8FAFC] text-xl font-bold text-[#0F172A] transition active:scale-95 hover:border-[#2563EB] hover:bg-[#EEF3FF] hover:text-[#2563EB] disabled:opacity-40"
              >
                0
              </button>
              <button
                type="button"
                disabled={busy || pin.length === 0}
                onClick={handleBackspace}
                className="flex h-14 items-center justify-center rounded-2xl border border-[#E2E8F0] bg-white text-[#475569] transition active:scale-95 hover:bg-red-50 hover:text-[#EF4444] disabled:opacity-40"
              >
                <Delete className="h-5 w-5" />
              </button>
            </div>

            <button
              type="button"
              onClick={() => {
                setMode('email');
                setError('');
              }}
              className="mt-5 flex w-full items-center justify-center gap-1.5 rounded-xl bg-[#EEF3FF] py-2.5 text-xs font-bold text-[#2563EB] transition hover:bg-[#DBEAFE]"
            >
              <ShieldCheck className="h-4 w-4" />
              {t('pinEmailToggle')}
            </button>
          </div>
        ) : (
          <form onSubmit={(e) => void handleEmailSignIn(e)} className="mt-6 space-y-3">
            <div>
              <label className="text-xs font-semibold text-[#475569]">{t('emailLabel')}</label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-sm focus:border-[#2563EB] focus:bg-white focus:outline-none"
              />
            </div>
            <div>
              <label className="text-xs font-semibold text-[#475569]">{t('passwordLabel')}</label>
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="mt-1 w-full rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-sm focus:border-[#2563EB] focus:bg-white focus:outline-none"
              />
            </div>
            {error && (
              <div className="rounded-xl bg-red-50 px-3 py-2 text-xs font-semibold text-[#EF4444]">
                {error}
              </div>
            )}
            <button
              type="submit"
              disabled={busy}
              className="royal-gradient w-full rounded-xl py-3 text-sm font-bold text-white shadow-sm transition hover:opacity-95 disabled:opacity-60"
            >
              {busy ? t('loading') : t('signInBtn')}
            </button>
            <button
              type="button"
              onClick={() => {
                setMode('pin');
                setError('');
              }}
              className="w-full py-2 text-xs font-semibold text-[#64748B] hover:text-[#2563EB]"
            >
              {t('pinBackToKeypad')}
            </button>
          </form>
        )}

        <p className="mt-6 text-center text-[11px] font-medium text-[#94A3B8]">
          {t('brand')} • {t('copyright')}
        </p>
      </div>
    </div>
  );
}
