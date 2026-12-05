import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';

export default function DashboardRolesPage() {
  const [roles, setRoles] = useState([]);
  const [selectedRoleId, setSelectedRoleId] = useState(null);
  const [skillMap, setSkillMap] = useState(null);
  const [loading, setLoading] = useState(true);
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState('');

  const navigate = useNavigate();

  useEffect(() => {
    let active = true;
    async function loadRoles() {
      try {
        const list = await api.listRoles();
        if (!active) return;
        setRoles(list);
        if (list.length > 0) {
          setSelectedRoleId(list[0].id);
        }
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    }
    loadRoles();
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!selectedRoleId) return;
    let active = true;
    api.getRoleSkillMap(selectedRoleId)
      .then((data) => { if (active) setSkillMap(data); })
      .catch((err) => { if (active) setError(err.message); });
    return () => { active = false; };
  }, [selectedRoleId]);

  const handleStartAssessment = async () => {
    if (!selectedRoleId) return;
    setStarting(true);
    setError('');
    try {
      const attempt = await api.startAttempt(selectedRoleId);
      navigate(`/attempts/${attempt.attemptId}`);
    } catch (err) {
      setError(err.message);
      setStarting(false);
    }
  };

  if (loading) {
    return <div className="card">Loading roles and skill map...</div>;
  }

  return (
    <div>
      <div className="card" style={{ background: 'var(--emerald-900)', color: '#ffffff' }}>
        <h1 style={{ margin: '0 0 0.4rem', fontSize: '1.6rem' }}>
          Select Your Target Entry-Level Role
        </h1>
        <p style={{ margin: 0, opacity: 0.9, maxWidth: 740 }}>
          Listing a skill on a resume does not prove practical readiness. Pick a role to inspect its
          required skill map, complete short practical tasks, and uncover demonstrated strengths vs. gaps.
        </p>
      </div>

      {error && <div className="alert alert-error" style={{ marginTop: '1rem' }}>{error}</div>}

      <div className="grid-2" style={{ marginTop: '1.25rem' }}>
        {roles.map((role) => (
          <div
            key={role.id}
            className="card"
            style={{
              borderColor: selectedRoleId === role.id ? 'var(--emerald-900)' : 'var(--border-color)',
              borderWidth: selectedRoleId === role.id ? 2 : 1,
            }}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <span className="badge badge-demonstrated">MVP Active Role</span>
              <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>{role.code}</span>
            </div>
            <h2 style={{ margin: '0.6rem 0 0.4rem' }}>{role.title}</h2>
            <p style={{ color: 'var(--text-muted)', fontSize: '0.94rem', margin: '0 0 1rem' }}>
              {role.description}
            </p>
            <button
              type="button"
              className="btn btn-primary"
              onClick={handleStartAssessment}
              disabled={starting}
            >
              {starting ? 'Starting Assessment...' : 'Start Practical Assessment'}
            </button>
          </div>
        ))}

        <div className="card" style={{ opacity: 0.72, borderStyle: 'dashed' }}>
          <span className="badge badge-untested">Planned Future Role</span>
          <h2 style={{ margin: '0.6rem 0 0.4rem' }}>Full-Stack Developer Intern</h2>
          <p style={{ color: 'var(--text-muted)', fontSize: '0.94rem', margin: 0 }}>
            Outside the initial 15–20 day MVP prototype scope. Future releases will expand beyond the
            Java Developer Intern track.
          </p>
        </div>
      </div>

      {skillMap && (
        <div className="card" style={{ marginTop: '1.25rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem' }}>
            <div>
              <h2 style={{ margin: 0 }}>Skill Map — {skillMap.role.title}</h2>
              <p style={{ margin: '0.25rem 0 0', color: 'var(--text-muted)', fontSize: '0.9rem' }}>
                Each skill requires at least <strong>75%</strong> score across minimum required tasks to earn <strong>Demonstrated</strong> status.
              </p>
            </div>
          </div>

          <div className="grid-4" style={{ marginTop: '1rem' }}>
            {skillMap.skills.map((s) => (
              <div
                key={s.skillId}
                style={{
                  border: '1px solid var(--border-color)',
                  borderRadius: 8,
                  padding: '0.95rem',
                  background: '#fafcfb',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.35rem' }}>
                  <span className="badge badge-neutral">{Number(s.weightPercent)}% Weight</span>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                    Pass: {Number(s.demonstratedThreshold)}%
                  </span>
                </div>
                <h3 style={{ margin: '0.35rem 0', fontSize: '1.02rem' }}>{s.skillName}</h3>
                <p style={{ fontSize: '0.85rem', color: 'var(--text-muted)', margin: '0 0 0.65rem' }}>
                  {s.skillDescription}
                </p>
                <div style={{ fontSize: '0.82rem', fontWeight: 600, color: 'var(--emerald-800)' }}>
                  {s.assessmentQuestionCount} assessment tasks · {s.practiceQuestionCount} practice drills
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
