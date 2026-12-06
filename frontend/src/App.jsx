import { Suspense, lazy } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Navbar from './components/Navbar';
import StudyDoodleBackground from './components/StudyDoodleBackground';
import { AuthProvider, useAuth } from './context/AuthContext';

const AssessmentPage = lazy(() => import('./pages/AssessmentPage'));
const DashboardRolesPage = lazy(() => import('./pages/DashboardRolesPage'));
const JobAnalyzerPage = lazy(() => import('./pages/JobAnalyzerPage'));
const LandingPage = lazy(() => import('./pages/LandingPage'));
const LoginPage = lazy(() => import('./pages/LoginPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const ProgressPage = lazy(() => import('./pages/ProgressPage'));
const ReportPage = lazy(() => import('./pages/ReportPage'));
const RoadmapPage = lazy(() => import('./pages/RoadmapPage'));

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
        <Suspense fallback={<div className="card">Loading page...</div>}>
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
          <Route
            path="/roadmap"
            element={
              <ProtectedRoute>
                <RoadmapPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/attempts/:attemptId/roadmap"
            element={
              <ProtectedRoute>
                <RoadmapPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/job-analyzer"
            element={
              <ProtectedRoute>
                <JobAnalyzerPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/profile"
            element={
              <ProtectedRoute>
                <ProfilePage />
              </ProtectedRoute>
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </Suspense>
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
