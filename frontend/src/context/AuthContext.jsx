import { createContext, useCallback, useContext, useState } from 'react';
import {
  api,
  clearAuthSession,
  getStoredToken,
  getStoredUser,
  saveAuthSession,
} from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => getStoredToken());
  const [user, setUser] = useState(() => getStoredUser());

  const login = async (email, password) => {
    const res = await api.login({ email, password });
    saveAuthSession(res.token, res.user);
    setToken(res.token);
    setUser(res.user);
    return res.user;
  };

  const register = async (fullName, email, password, userRole = 'STUDENT') => {
    const res = await api.register({ fullName, email, password, userRole });
    saveAuthSession(res.token, res.user);
    setToken(res.token);
    setUser(res.user);
    return res.user;
  };

  const loginWithGoogle = useCallback(async (credential) => {
    const res = await api.googleLogin(credential);
    saveAuthSession(res.token, res.user);
    setToken(res.token);
    setUser(res.user);
    return res.user;
  }, []);

  const updateUserSummary = useCallback((nextUser) => {
    if (!nextUser) return;
    const currentToken = getStoredToken();
    if (currentToken) {
      saveAuthSession(currentToken, nextUser);
    }
    setUser(nextUser);
  }, []);

  const logout = () => {
    clearAuthSession();
    setToken(null);
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ token, user, isAuthenticated: Boolean(token), login, register, loginWithGoogle, updateUserSummary, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
