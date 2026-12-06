import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

function getInitials(name) {
  const parts = (name || '').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'U';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export default function Navbar() {
  const { user, isAuthenticated, logout } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const navigate = useNavigate();

  const handleLogout = () => {
    setMenuOpen(false);
    logout();
    navigate('/');
  };

  const closeMenu = () => setMenuOpen(false);

  return (
    <header className="topbar">
      <div className="topbar-inner">
        <Link to="/" className="topbar-brand" onClick={closeMenu}>
          <span>SKILLGAP SIMULATOR</span>
        </Link>

        {isAuthenticated ? (
          <>
            <button
              type="button"
              className="topbar-toggle"
              aria-label="Toggle navigation menu"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((prev) => !prev)}
            >
              {menuOpen ? 'Close' : 'Menu'}
            </button>

            <div className={`topbar-menu ${menuOpen ? 'is-open' : ''}`}>
              <nav className="topbar-nav" aria-label="Main navigation">
                <NavLink to="/" end onClick={closeMenu}>
                  Roles &amp; Skills
                </NavLink>
                <NavLink to="/roadmap" onClick={closeMenu}>
                  Roadmap
                </NavLink>
                <NavLink to="/job-analyzer" onClick={closeMenu}>
                  Job Analyzer
                </NavLink>
                <NavLink to="/progress" onClick={closeMenu}>
                  Progress
                </NavLink>
              </nav>

              <div className="topbar-actions">
                <NavLink
                  to="/profile"
                  className="topbar-profile-pill"
                  title={user?.fullName || 'Profile'}
                  onClick={closeMenu}
                >
                  <span className="topbar-avatar" aria-hidden="true">
                    {getInitials(user?.fullName)}
                  </span>
                  <span className="topbar-profile-name">
                    {user?.fullName || 'Profile'}
                  </span>
                </NavLink>
                <button type="button" className="btn btn-secondary btn-sm" onClick={handleLogout}>
                  Sign Out
                </button>
              </div>
            </div>
          </>
        ) : (
          <nav className="topbar-nav topbar-nav--guest" aria-label="Guest navigation">
            <NavLink to="/login">Sign In</NavLink>
            <Link to="/login?mode=register" className="btn btn-secondary btn-sm">
              Get Started
            </Link>
          </nav>
        )}
      </div>
    </header>
  );
}
