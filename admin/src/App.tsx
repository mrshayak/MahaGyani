import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AdminLayout } from './components/AdminLayout.tsx';
import { AdminProvider, useAdmin } from './context/AdminDataContext.tsx';
import { ApkSenderPage } from './pages/ApkSenderPage.tsx';
import { CacheVaultPage } from './pages/CacheVaultPage.tsx';
import { DashboardPage } from './pages/DashboardPage.tsx';
import { LeaderboardSettingsPage } from './pages/LeaderboardSettingsPage.tsx';
import { LoginPage } from './pages/LoginPage.tsx';
import { ModerationPage } from './pages/ModerationPage.tsx';
import { QuestionEditorPage } from './pages/QuestionEditorPage.tsx';
import { UsersSquadsPage } from './pages/UsersSquadsPage.tsx';

function ProtectedShell() {
  const { isUnlocked } = useAdmin();
  if (!isUnlocked) {
    return <Navigate to="/admin/login" replace />;
  }
  return <AdminLayout />;
}

export function App() {
  return (
    <AdminProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/admin/login" element={<LoginPage />} />
          <Route path="/admin" element={<ProtectedShell />}>
            <Route index element={<Navigate to="dashboard" replace />} />
            <Route path="dashboard" element={<DashboardPage />} />
            <Route path="moderation" element={<ModerationPage />} />
            <Route path="tests/:id/edit" element={<QuestionEditorPage />} />
            <Route path="cache" element={<CacheVaultPage />} />
            <Route path="users" element={<UsersSquadsPage />} />
            <Route path="leaderboard" element={<LeaderboardSettingsPage />} />
            <Route path="apk" element={<ApkSenderPage />} />
            <Route path="broadcast" element={<LeaderboardSettingsPage />} />
            <Route path="settings" element={<LeaderboardSettingsPage />} />
          </Route>
          <Route path="*" element={<Navigate to="/admin/dashboard" replace />} />
        </Routes>
      </BrowserRouter>
    </AdminProvider>
  );
}

export default App;
