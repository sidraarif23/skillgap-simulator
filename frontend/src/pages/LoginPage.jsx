import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function LoginPage() {
  const [mode, setMode] = useState('login');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [resetCode, setResetCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [infoMessage, setInfoMessage] = useState('');
  const [devResetCode, setDevResetCode] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [googleClientId, setGoogleClientId] = useState(
    import.meta.env.VITE_GOOGLE_CLIENT_ID || ''
  );

  const googleButtonRef = useRef(null);
  const { login, register, loginWithGoogle } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    if (googleClientId) return;
    let active = true;
    api.getAuthConfig()
      .then((cfg) => {
        if (active && cfg?.googleClientId) {
          setGoogleClientId(cfg.googleClientId);
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [googleClientId]);

  useEffect(() => {
    if (!googleClientId || !googleButtonRef.current) return;

    let cancelled = false;
    let timerId = null;

    const renderGoogleButton = () => {
      if (cancelled || !googleButtonRef.current || !window.google?.accounts?.id) {
        return false;
      }
      window.google.accounts.id.initialize({
        client_id: googleClientId,
        callback: async (response) => {
          if (!response?.credential) return;
          setError('');
          setLoading(true);
          try {
            await loginWithGoogle(response.credential);
            navigate('/');
          } catch (err) {
            setError(err.message);
          } finally {
            setLoading(false);
          }
        },
      });
      googleButtonRef.current.innerHTML = '';
      window.google.accounts.id.renderButton(googleButtonRef.current, {
        theme: 'outline',
        size: 'large',
        text: 'continue_with',
        width: 396,
      });
      return true;
    };

    if (!renderGoogleButton()) {
      timerId = window.setInterval(() => {
        if (renderGoogleButton() && timerId) {
          window.clearInterval(timerId);
        }
      }, 250);
    }

    return () => {
      cancelled = true;
      if (timerId) window.clearInterval(timerId);
    };
  }, [googleClientId, loginWithGoogle, navigate, mode]);

  const switchMode = (nextMode) => {
    setMode(nextMode);
    setError('');
    if (nextMode === 'login' || nextMode === 'register') {
      setInfoMessage('');
      setDevResetCode('');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setInfoMessage('');
    setLoading(true);
    try {
      if (mode === 'login') {
        await login(email, password);
        navigate('/');
      } else if (mode === 'register') {
        await register(fullName, email, password, 'STUDENT');
        navigate('/');
      } else if (mode === 'forgot') {
        const res = await api.forgotPassword(email);
        setInfoMessage(res.message);
        setDevResetCode(res.devResetCode || '');
        setResetCode(res.devResetCode || '');
        setMode('reset');
      } else if (mode === 'reset') {
        const res = await api.resetPassword({
          email,
          code: resetCode,
          newPassword,
        });
        setPassword('');
        setResetCode('');
        setNewPassword('');
        setDevResetCode('');
        setInfoMessage(res.message);
        setMode('login');
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleDemoLogin = async () => {
    setError('');
    setLoading(true);
    try {
      await login('student@skillgap.edu', 'student123');
      navigate('/');
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ maxWidth: 460, margin: '2rem auto' }}>
      <div className="card">
        <h1 style={{ marginTop: 0, color: 'var(--emerald-900)', fontSize: '1.5rem' }}>
          {mode === 'login'
            ? 'Sign In to SkillGap Simulator'
            : mode === 'register'
              ? 'Create Student Account'
              : mode === 'forgot'
                ? 'Forgot Password'
                : 'Reset Your Password'}
        </h1>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.92rem', marginTop: 0 }}>
          {mode === 'forgot'
            ? 'Enter your registered email to receive a 6-digit password reset code.'
            : mode === 'reset'
              ? 'Enter the 6-digit code and choose a new password.'
              : 'Assess your practical readiness with evidence-based tasks and targeted practice.'}
        </p>

        {(mode === 'login' || mode === 'register') && (
          <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '1.25rem' }}>
            <button
              type="button"
              className={`btn btn-sm ${mode === 'login' ? 'btn-primary' : 'btn-outline'}`}
              onClick={() => switchMode('login')}
            >
              Sign In
            </button>
            <button
              type="button"
              className={`btn btn-sm ${mode === 'register' ? 'btn-primary' : 'btn-outline'}`}
              onClick={() => switchMode('register')}
            >
              Register
            </button>
          </div>
        )}

        {error && <div className="alert alert-error">{error}</div>}
        {infoMessage && <div className="alert alert-success">{infoMessage}</div>}
        {devResetCode && mode === 'reset' && (
          <div className="alert alert-info" style={{ fontSize: '0.84rem' }}>
            SMTP email is not configured — Dev Reset Code: <strong><code>{devResetCode}</code></strong> (valid for 15 minutes)
          </div>
        )}

        <form onSubmit={handleSubmit}>
          {mode === 'register' && (
            <div style={{ marginBottom: '0.9rem' }}>
              <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                Full Name
              </label>
              <input
                className="input"
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="e.g., Ananya Verma"
              />
            </div>
          )}

          <div style={{ marginBottom: '0.9rem' }}>
            <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
              Email Address
            </label>
            <input
              className="input"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="student@skillgap.edu"
            />
          </div>

          {(mode === 'login' || mode === 'register') && (
            <div style={{ marginBottom: '1.1rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.3rem' }}>
                <label style={{ fontWeight: 600 }}>Password</label>
                {mode === 'login' && (
                  <button
                    type="button"
                    onClick={() => switchMode('forgot')}
                    style={{
                      background: 'none',
                      border: 'none',
                      padding: 0,
                      color: 'var(--emerald-800)',
                      fontSize: '0.84rem',
                      fontWeight: 600,
                      cursor: 'pointer',
                    }}
                  >
                    Forgot password?
                  </button>
                )}
              </div>
              <input
                className="input"
                type="password"
                required
                minLength={6}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Minimum 6 characters"
              />
            </div>
          )}

          {mode === 'reset' && (
            <>
              <div style={{ marginBottom: '0.9rem' }}>
                <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  6-Digit Reset Code
                </label>
                <input
                  className="input"
                  type="text"
                  required
                  minLength={6}
                  maxLength={20}
                  value={resetCode}
                  onChange={(e) => setResetCode(e.target.value)}
                  placeholder="Enter 6-digit code"
                />
              </div>
              <div style={{ marginBottom: '1.1rem' }}>
                <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  New Password
                </label>
                <input
                  className="input"
                  type="password"
                  required
                  minLength={6}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Minimum 6 characters"
                />
              </div>
            </>
          )}

          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={loading}>
            {loading
              ? 'Please wait...'
              : mode === 'login'
                ? 'Sign In'
                : mode === 'register'
                  ? 'Create Account'
                  : mode === 'forgot'
                    ? 'Send Reset Code'
                    : 'Reset Password'}
          </button>

          {(mode === 'forgot' || mode === 'reset') && (
            <button
              type="button"
              className="btn btn-outline"
              style={{ width: '100%', marginTop: '0.6rem' }}
              onClick={() => switchMode('login')}
              disabled={loading}
            >
              Back to Sign In
            </button>
          )}
        </form>

        {(mode === 'login' || mode === 'register') && (
          <>
            <hr style={{ margin: '1.25rem 0', border: 0, borderTop: '1px solid var(--border-color)' }} />

            <div style={{ marginBottom: '1rem' }}>
              {googleClientId ? (
                <div ref={googleButtonRef} style={{ display: 'flex', justifyContent: 'center' }} />
              ) : (
                <div className="alert alert-info" style={{ fontSize: '0.82rem', marginBottom: 0 }}>
                  Google Sign-In is ready — add <code>GOOGLE_CLIENT_ID</code> to <code>.env</code> and restart the backend to display the Google button.
                </div>
              )}
            </div>

            <div style={{ textAlign: 'center' }}>
              <p style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '0.6rem' }}>
                Quick Academic Demo Account: <code>student@skillgap.edu</code> / <code>student123</code>
              </p>
              <button
                type="button"
                className="btn btn-secondary"
                style={{ width: '100%' }}
                onClick={handleDemoLogin}
                disabled={loading}
              >
                One-Click Demo Student Login
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
