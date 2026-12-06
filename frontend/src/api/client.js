const TOKEN_KEY = 'skillgap_token';
const USER_KEY = 'skillgap_user';

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function getStoredUser() {
  const raw = localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

export function saveAuthSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearAuthSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

/**
 * Lightweight fetch wrapper that injects the Bearer token and parses JSON errors.
 */
async function apiFetch(path, options = {}) {
  const token = getStoredToken();
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const response = await fetch(path, { ...options, headers });
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { error: response.ok ? 'Invalid server response format.' : `Request failed (${response.status})` };
    }
  }

  if (response.status === 401 && token && !path.startsWith('/api/auth/')) {
    clearAuthSession();
  }

  if (!response.ok) {
    const message = data?.error || `Request failed (${response.status})`;
    throw new Error(message);
  }
  return data;
}

export const api = {
  register: (payload) =>
    apiFetch('/api/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
  login: (payload) =>
    apiFetch('/api/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
  getAuthConfig: () => apiFetch('/api/auth/config'),
  googleLogin: (credential) =>
    apiFetch('/api/auth/google', { method: 'POST', body: JSON.stringify({ credential }) }),
  forgotPassword: (email) =>
    apiFetch('/api/auth/forgot-password', { method: 'POST', body: JSON.stringify({ email }) }),
  resetPassword: (payload) =>
    apiFetch('/api/auth/reset-password', { method: 'POST', body: JSON.stringify(payload) }),
  listRoles: (query = '') =>
    apiFetch(query ? `/api/roles?query=${encodeURIComponent(query)}` : '/api/roles'),
  listPopularRoles: () => apiFetch('/api/roles/popular'),
  searchRoles: (q) => apiFetch(`/api/roles/search?q=${encodeURIComponent(q)}`),
  listSkillCatalog: () => apiFetch('/api/roles/skills/catalog'),
  getRoleSkillMap: (roleId) => apiFetch(`/api/roles/${roleId}/skills`),
  getAssessmentStatus: (roleId) => apiFetch(`/api/roles/${roleId}/assessment/status`),
  generateRoleAssessment: (roleId, payload = {}) =>
    apiFetch(`/api/roles/${roleId}/assessment/generate`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  analyzeRole: (payload) =>
    apiFetch('/api/roles/analyze', { method: 'POST', body: JSON.stringify(payload) }),
  applyRoleAnalysis: (roleId, payload) =>
    apiFetch(`/api/roles/${roleId}/apply-analysis`, { method: 'POST', body: JSON.stringify(payload) }),
  createCustomRole: (payload) =>
    apiFetch('/api/roles/custom', { method: 'POST', body: JSON.stringify(payload) }),
  selectCareerGoal: (payload) =>
    apiFetch('/api/roles/goals', { method: 'POST', body: JSON.stringify(payload) }),
  listUserGoals: () => apiFetch('/api/roles/goals'),
  archiveUserGoal: (goalId) =>
    apiFetch(`/api/roles/goals/${goalId}`, { method: 'DELETE' }),
  getSqlSandboxSchema: () => apiFetch('/api/sandbox/schema'),
  startAttempt: (roleId) =>
    apiFetch('/api/attempts', { method: 'POST', body: JSON.stringify({ roleId }) }),
  getAttempt: (attemptId) => apiFetch(`/api/attempts/${attemptId}`),
  submitAnswer: (attemptId, questionId, submittedAnswer) =>
    apiFetch(`/api/attempts/${attemptId}/submit`, {
      method: 'POST',
      body: JSON.stringify({ questionId, submittedAnswer }),
    }),
  completeAttempt: (attemptId) =>
    apiFetch(`/api/attempts/${attemptId}/complete`, { method: 'POST' }),
  getAttemptReport: (attemptId) => apiFetch(`/api/attempts/${attemptId}/report`),
  submitPracticeRecommendation: (recommendationId, submittedAnswer) =>
    apiFetch(`/api/practice/recommendations/${recommendationId}/submit`, {
      method: 'POST',
      body: JSON.stringify({ submittedAnswer }),
    }),
  getProgressHistory: (roleId) =>
    apiFetch(roleId ? `/api/progress/history?roleId=${roleId}` : '/api/progress/history'),
  generateRoadmap: (payload = {}) =>
    apiFetch('/api/roadmaps/generate', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getCurrentRoadmap: (roleId) =>
    apiFetch(roleId ? `/api/roadmaps/current?roleId=${roleId}` : '/api/roadmaps/current'),
  getRoadmapForAttempt: (attemptId) => apiFetch(`/api/roadmaps/attempt/${attemptId}`),
  getRoadmapById: (roadmapId) => apiFetch(`/api/roadmaps/${roadmapId}`),
  listRoadmapHistory: (roleId) =>
    apiFetch(roleId ? `/api/roadmaps/history?roleId=${roleId}` : '/api/roadmaps/history'),
  updateModuleChecklist: (moduleId, payload) =>
    apiFetch(`/api/roadmaps/modules/${moduleId}/checklist`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  completeModule: (moduleId, payload = {}) =>
    apiFetch(`/api/roadmaps/modules/${moduleId}/complete`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  startModule: (moduleId) =>
    apiFetch(`/api/roadmaps/modules/${moduleId}/start`, { method: 'POST' }),
  trackModuleTime: (moduleId, deltaSeconds) =>
    apiFetch(`/api/roadmaps/modules/${moduleId}/time`, {
      method: 'POST',
      body: JSON.stringify({ deltaSeconds }),
    }),
  markResourceStudied: (moduleId, resourceId, payload) =>
    apiFetch(`/api/roadmaps/modules/${moduleId}/resources/${resourceId}/studied`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  submitRoadmapExercise: (exerciseId, payload) =>
    apiFetch(`/api/roadmaps/exercises/${exerciseId}/submit`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  submitMiniProject: (miniProjectId, payload) =>
    apiFetch(`/api/roadmaps/projects/${miniProjectId}/submit`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  adaptRoadmap: (payload = {}) =>
    apiFetch('/api/roadmaps/adapt', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getProgressDashboard: (roleId) =>
    apiFetch(roleId ? `/api/progress/dashboard?roleId=${roleId}` : '/api/progress/dashboard'),
  analyzeJobDescription: (payload) =>
    apiFetch('/api/job-analyses', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  listJobAnalyses: () => apiFetch('/api/job-analyses'),
  getJobAnalysis: (analysisId) => apiFetch(`/api/job-analyses/${analysisId}`),
  deleteJobAnalysis: (analysisId) =>
    apiFetch(`/api/job-analyses/${analysisId}`, { method: 'DELETE' }),
  getProfile: () => apiFetch('/api/profile'),
  updateProfile: (payload) =>
    apiFetch('/api/profile', {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  createAccomplishment: (payload) =>
    apiFetch('/api/profile/accomplishments', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateAccomplishment: (accomplishmentId, payload) =>
    apiFetch(`/api/profile/accomplishments/${accomplishmentId}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  deleteAccomplishment: (accomplishmentId) =>
    apiFetch(`/api/profile/accomplishments/${accomplishmentId}`, {
      method: 'DELETE',
    }),
};
