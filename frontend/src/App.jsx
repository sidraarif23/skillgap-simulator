import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Navbar from './components/Navbar';
import StudyDoodleBackground from './components/StudyDoodleBackground';
import { AuthProvider, useAuth } from './context/AuthContext';
import AssessmentPage from './pages/AssessmentPage';
import DashboardRolesPage from './pages/DashboardRolesPage';
import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import ProgressPage from './pages/ProgressPage';
import ReportPage from './pages/ReportPage';

function ProtectedRoute({ children }) {
  const { isAuthenticated } = useAuth();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

function HomeRoute() {
  const { isAuthenticated } = useAuth();
  return isAuthenticated ? <DashboardRolesPage /> : <LandingPage />;
}

function AppShell() {
  const { isAuthenticated } = useAuth();
  const { pathname } = useLocation();
  const doodleVariant =
    pathname === '/login'
      ? 'auth'
      : pathname === '/welcome' || (pathname === '/' && !isAuthenticated)
        ? 'landing'
        : 'inner';

  return (
    <div className="app-shell">
      <StudyDoodleBackground variant={doodleVariant} />
      <Navbar />
      <main className="main-container">
        <Routes>
          <Route path="/" element={<HomeRoute />} />
          <Route path="/welcome" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route
            path="/attempts/:attemptId"
            element={
              <ProtectedRoute>
                <AssessmentPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/attempts/:attemptId/report"
            element={
              <ProtectedRoute>
                <ReportPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/progress"
            element={
              <ProtectedRoute>
                <ProgressPage />
              </ProtectedRoute>
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <AppShell />
    </AuthProvider>
  );
}
