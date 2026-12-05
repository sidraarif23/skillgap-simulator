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
  const data = text ? JSON.parse(text) : null;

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
  listRoles: () => apiFetch('/api/roles'),
  getRoleSkillMap: (roleId) => apiFetch(`/api/roles/${roleId}/skills`),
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
};
