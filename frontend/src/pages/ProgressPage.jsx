import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { ProficiencyBadge } from '../components/StatusBadge';

export default function ProgressPage() {
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    api.getProgressHistory()
      .then((data) => { if (active) setHistory(data); })
      .catch((err) => { if (active) setError(err.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  if (loading) return <div className="card">Loading progress history...</div>;
  if (error) return <div className="alert alert-error">{error}</div>;

  return (
    <div>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
        <div>
          <h1 style={{ margin: 0, color: 'var(--emerald-900)', fontSize: '1.45rem' }}>
            Assessment Progress History
          </h1>
          <p style={{ margin: '0.25rem 0 0', color: 'var(--text-muted)', fontSize: '0.92rem' }}>
            Compare skill scores and readiness transitions across repeated assessment attempts.
          </p>
        </div>
        <Link to="/" className="btn btn-primary">
          Start New Attempt
        </Link>
      </div>

      {history.length === 0 ? (
        <div className="card" style={{ marginTop: '1rem' }}>
          <p style={{ margin: 0, color: 'var(--text-muted)' }}>
            No completed assessments yet. Start your first assessment from the Roles &amp; Skill Map page to generate your baseline skill profile.
          </p>
        </div>
      ) : (
        history.map((item) => {
          const delta = Number(item.scoreDelta);
          return (
            <div key={item.attemptId} className="card" style={{ marginTop: '1rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
                <div>
                  <h2 style={{ margin: 0, fontSize: '1.15rem' }}>
                    Attempt #{item.attemptNumber} — {item.roleTitle}
                  </h2>
                  <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: '0.2rem' }}>
                    Completed: {item.completedAt ? new Date(item.completedAt).toLocaleString() : '—'} · {item.readinessLabel}
                  </div>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
                  <div style={{ textAlign: 'right' }}>
                    <div style={{ fontWeight: 700, fontSize: '1.2rem', color: 'var(--emerald-900)' }}>
                      {Number(item.overallScore).toFixed(1)}%
                    </div>
                    {item.attemptNumber > 1 && (
                      <div style={{ fontSize: '0.8rem', color: delta >= 0 ? 'var(--status-demo-fg)' : 'var(--danger-fg)', fontWeight: 600 }}>
                        {delta >= 0 ? `+${delta.toFixed(1)}%` : `${delta.toFixed(1)}%`} vs previous
                      </div>
                    )}
                  </div>
                  <Link to={`/attempts/${item.attemptId}/report`} className="btn btn-secondary btn-sm">
                    View Report
                  </Link>
                </div>
              </div>

              <div className="table-wrap" style={{ marginTop: '0.85rem' }}>
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Skill</th>
                      <th>Score</th>
                      <th>Change</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {item.skills.map((s) => {
                      const skillDelta = Number(s.percentageDelta);
                      return (
                        <tr key={s.skillId}>
                          <td><strong>{s.skillName}</strong></td>
                          <td>{Number(s.percentage).toFixed(1)}%</td>
                          <td>
                            {item.attemptNumber > 1 ? (
                              <span style={{ color: skillDelta >= 0 ? 'var(--status-demo-fg)' : 'var(--danger-fg)', fontWeight: 600 }}>
                                {skillDelta >= 0 ? `+${skillDelta.toFixed(1)}%` : `${skillDelta.toFixed(1)}%`}
                              </span>
                            ) : (
                              'Baseline'
                            )}
                          </td>
                          <td>
                            <ProficiencyBadge status={s.proficiencyStatus} />
                            {s.previousStatus && s.previousStatus !== s.proficiencyStatus && (
                              <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginLeft: '0.5rem' }}>
                                (from {s.previousStatus.replace('_', ' ')})
                              </span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            </div>
          );
        })
      )}
    </div>
  );
}
