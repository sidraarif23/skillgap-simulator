import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <header className="topbar">
      <div className="topbar-brand">
        <span>SKILLGAP SIMULATOR</span>
        <span className="topbar-sub">Evidence-Based Job-Readiness Platform</span>
      </div>

      {isAuthenticated && (
        <nav className="topbar-nav">
          <NavLink to="/" end>
            Roles &amp; Skill Map
          </NavLink>
          <NavLink to="/progress">
            Progress History
          </NavLink>
          <span style={{ fontSize: '0.85rem', opacity: 0.9 }}>
            {user?.fullName}
          </span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={handleLogout}>
            Sign Out
          </button>
        </nav>
      )}
    </header>
  );
}
