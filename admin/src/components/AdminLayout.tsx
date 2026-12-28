import {
  Bell,
  ChevronRight,
  Database,
  LayoutDashboard,
  Link2,
  LogOut,
  Search,
  Settings,
  ShieldCheck,
  Smartphone,
  Trophy,
  Users,
  Zap,
} from 'lucide-react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useAdmin } from '../context/AdminDataContext.tsx';
import { isSupabaseConfigured } from '../lib/supabase.ts';

export function AdminLayout() {
  const { t, lang, toggleLang, searchQuery, setSearchQuery, lockSession, tests } = useAdmin();
  const location = useLocation();
  const pendingCount = tests.filter((x) => !x.is_deleted && x.moderation_status === 'pending').length;

  const navItems = [
    { to: '/admin/dashboard', label: t('navDashboard'), icon: LayoutDashboard },
    { to: '/admin/moderation', label: t('navModeration'), icon: ShieldCheck, badge: pendingCount },
    { to: '/admin/cache', label: t('navCache'), icon: Link2 },
    { to: '/admin/users', label: t('navUsers'), icon: Users },
    { to: '/admin/leaderboard', label: t('navLeaderboard'), icon: Trophy },
    { to: '/admin/apk', label: t('navApk'), icon: Smartphone },
    { to: '/admin/settings', label: t('navSettings'), icon: Settings },
  ];

  const mobileTabs = [
    { to: '/admin/dashboard', label: t('navDashboard'), icon: LayoutDashboard },
    { to: '/admin/moderation', label: t('navModeration'), icon: ShieldCheck },
    { to: '/admin/apk', label: t('navApk'), icon: Smartphone },
    { to: '/admin/users', label: t('mobileSquads'), icon: Users },
    { to: '/admin/settings', label: t('mobileSettings'), icon: Settings },
  ];

  const pageTitle = (() => {
    const p = location.pathname;
    if (p.includes('/edit')) return t('editorTitle');
    if (p.includes('/moderation')) return t('moderationQueue');
    if (p.includes('/cache')) return t('cacheVaultTitle');
    if (p.includes('/users')) return t('usersTitle');
    if (p.includes('/apk')) return t('apkTitle');
    if (p.includes('/leaderboard')) return t('leaderboardControl');
    if (p.includes('/settings') || p.includes('/broadcast')) return t('ranksSettingsTitle');
    return `${t('brand')} ${t('subtitle')}`;
  })();

  return (
    <div className="min-h-screen bg-[#F4F7FC] text-[#0F172A]">
      {/* Fixed Desktop Sidebar Rail (240px) */}
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-[240px] flex-col border-r border-[#E2E8F0] bg-white lg:flex">
        <div className="flex items-center gap-2.5 px-5 py-5">
          <div className="royal-gradient flex h-9 w-9 items-center justify-center rounded-xl text-white shadow-sm">
            <Zap className="h-5 w-5" fill="currentColor" />
          </div>
          <div className="min-w-0">
            <div className="truncate text-base font-extrabold tracking-tight text-[#0F172A]">
              {t('brand')}
            </div>
            <div className="truncate text-[11px] font-medium text-[#64748B]">{t('copyright')}</div>
          </div>
        </div>

        <nav className="mt-2 flex-1 space-y-1 px-3">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-semibold transition ${
                    isActive
                      ? 'royal-gradient text-white shadow-sm'
                      : 'text-[#475569] hover:bg-[#EEF3FF] hover:text-[#2563EB]'
                  }`
                }
              >
                <Icon className="h-4.5 w-4.5 shrink-0" />
                <span className="flex-1 truncate">{item.label}</span>
                {item.badge && item.badge > 0 ? (
                  <span className="rounded-full bg-[#F59E0B] px-2 py-0.5 text-[10px] font-bold text-white">
                    {item.badge}
                  </span>
                ) : null}
              </NavLink>
            );
          })}
        </nav>

        <div className="border-t border-[#E2E8F0] p-3">
          <div className="flex items-center gap-3 rounded-2xl bg-[#F4F7FC] p-2.5">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#2563EB] text-xs font-bold text-white">
              MG
            </div>
            <div className="min-w-0 flex-1">
              <div className="truncate text-xs font-bold text-[#0F172A]">MahaGyani Admin</div>
              <div className="flex items-center gap-1 text-[11px] font-medium text-[#10B981]">
                <span className="h-1.5 w-1.5 rounded-full bg-[#10B981]" />
                {t('adminActive')}
              </div>
            </div>
            <button
              type="button"
              onClick={() => void lockSession()}
              title={t('signOut')}
              className="rounded-lg p-1.5 text-[#64748B] transition hover:bg-white hover:text-[#EF4444]"
            >
              <LogOut className="h-4 w-4" />
            </button>
          </div>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="lg:pl-[240px]">
        {/* Sticky Top Bar */}
        <header className="sticky top-0 z-20 border-b border-[#E2E8F0] bg-white/95 backdrop-blur-md">
          <div className="flex h-16 items-center justify-between gap-3 px-4 lg:px-7">
            <div className="flex min-w-0 items-center gap-2.5">
              <div className="royal-gradient flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-white lg:hidden">
                <Zap className="h-4 w-4" fill="currentColor" />
              </div>
              <h1 className="truncate text-base font-bold text-[#0F172A] lg:text-lg">{pageTitle}</h1>
              <span className="hidden items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-[11px] font-bold text-[#059669] sm:inline-flex">
                <span className="h-1.5 w-1.5 rounded-full bg-[#10B981]" />
                {t('systemHealthy')}
              </span>
            </div>

            <div className="flex items-center gap-2 lg:gap-3">
              {/* Desktop Global Search */}
              <div className="relative hidden md:block">
                <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[#94A3B8]" />
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder={t('searchPlaceholder')}
                  className="w-60 rounded-full border border-[#E2E8F0] bg-[#F4F7FC] py-1.5 pr-4 pl-9 text-xs font-medium text-[#0F172A] placeholder:text-[#94A3B8] focus:border-[#2563EB] focus:bg-white focus:outline-none xl:w-72"
                />
              </div>

              {/* Bilingual EN / हिं Pill Toggle */}
              <button
                type="button"
                onClick={toggleLang}
                className="flex items-center gap-1 rounded-full border border-[#DBEAFE] bg-[#EEF3FF] p-0.5 text-xs font-bold transition hover:border-[#2563EB]"
              >
                <span
                  className={`rounded-full px-2.5 py-1 transition ${
                    lang === 'en' ? 'bg-[#2563EB] text-white' : 'text-[#2563EB]'
                  }`}
                >
                  EN
                </span>
                <span
                  className={`rounded-full px-2.5 py-1 transition ${
                    lang === 'hi' ? 'bg-[#2563EB] text-white' : 'text-[#2563EB]'
                  }`}
                >
                  हिं
                </span>
              </button>

              <NavLink
                to="/admin/moderation"
                className="relative hidden rounded-full border border-[#E2E8F0] bg-white p-2 text-[#475569] transition hover:bg-[#EEF3FF] hover:text-[#2563EB] sm:flex"
                title={t('navModeration')}
              >
                <Bell className="h-4 w-4" />
                {pendingCount > 0 && (
                  <span className="absolute top-1 right-1 h-2 w-2 rounded-full bg-[#F59E0B]" />
                )}
              </NavLink>

              <button
                type="button"
                onClick={() => void lockSession()}
                className="flex h-8 w-8 items-center justify-center rounded-full bg-[#EEF3FF] text-xs font-bold text-[#2563EB] lg:hidden"
                title={t('signOut')}
              >
                <LogOut className="h-4 w-4" />
              </button>
            </div>
          </div>

          {!isSupabaseConfigured && (
            <div className="flex items-center gap-2 border-t border-amber-200 bg-amber-50 px-4 py-2 text-xs font-semibold text-amber-800 lg:px-7">
              <Database className="h-4 w-4 shrink-0" />
              <span className="truncate">{t('supabaseNotConfigured')}</span>
              <ChevronRight className="ml-auto h-4 w-4 shrink-0" />
            </div>
          )}
        </header>

        {/* Page Body */}
        <main className="mx-auto max-w-[1360px] px-4 pt-5 pb-28 lg:px-7 lg:pb-10">
          <Outlet />
        </main>
      </div>

      {/* Mobile 4-Tab Floating Pill Bottom Navigation (< 1024px) */}
      <nav className="fixed inset-x-4 bottom-3 z-30 mx-auto max-w-md lg:hidden">
        <div className="flex items-center justify-around rounded-full border border-[#E2E8F0] bg-white/95 px-2 py-1.5 shadow-xl backdrop-blur-md">
          {mobileTabs.map((tab) => {
            const Icon = tab.icon;
            return (
              <NavLink
                key={tab.to}
                to={tab.to}
                className={({ isActive }) =>
                  `flex flex-col items-center gap-0.5 rounded-full px-3.5 py-1.5 text-[10px] font-bold transition ${
                    isActive ? 'bg-[#EEF3FF] text-[#2563EB]' : 'text-[#64748B]'
                  }`
                }
              >
                <Icon className="h-4.5 w-4.5" />
                <span>{tab.label}</span>
              </NavLink>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
