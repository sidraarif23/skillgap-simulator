import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { DifficultyBadge, PriorityBadge, ProficiencyBadge } from '../components/StatusBadge';

function formatMinutes(minutes) {
  const m = Number(minutes) || 0;
  if (m < 60) return `${m} min`;
  const hrs = Math.floor(m / 60);
  const rem = m % 60;
  return rem === 0 ? `${hrs} hr` : `${hrs} hr ${rem} min`;
}

export default function ProgressPage() {
  const navigate = useNavigate();
  const [history, setHistory] = useState([]);
  const [dashboard, setDashboard] = useState(null);
  const [roles, setRoles] = useState([]);
  const [selectedRoleId, setSelectedRoleId] = useState('');
  const [loading, setLoading] = useState(true);
  const [adapting, setAdapting] = useState(false);
  const [retaking, setRetaking] = useState(false);
  const [statusMessage, setStatusMessage] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    api.listRoles()
      .then((data) => { if (active) setRoles(data); })
      .catch(() => {});
    return () => { active = false; };
  }, []);

  const loadData = (roleIdVal) => {
    setLoading(true);
    setError('');
    return Promise.all([
      api.getProgressHistory(roleIdVal || undefined),
      api.getProgressDashboard(roleIdVal || undefined).catch(() => null),
    ])
      .then(([histData, dashData]) => {
        setHistory(histData);
        setDashboard(dashData);
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    loadData(selectedRoleId);
  }, [selectedRoleId]);

  const handleAdaptRoadmap = async () => {
    if (!dashboard) return;
    setAdapting(true);
    setError('');
    setStatusMessage('');
    try {
      const res = await api.adaptRoadmap({ roleId: dashboard.roleId, force: false });
      setStatusMessage(
        res.adapted
          ? `Adaptive Roadmap updated to v${res.roadmap.versionNumber}: ${res.reason}`
          : res.reason
      );
      await loadData(selectedRoleId);
    } catch (err) {
      setError(err.message);
    } finally {
      setAdapting(false);
    }
  };

  const handleRetake = async () => {
    if (!dashboard) return;
    setRetaking(true);
    setError('');
    try {
      const attempt = await api.startAttempt(dashboard.roleId);
      navigate(`/attempts/${attempt.attemptId}`);
    } catch (err) {
      setError(err.message);
      setRetaking(false);
    }
  };

  if (loading) return <div className="card">Loading adaptive progress dashboard...</div>;
  if (error && !dashboard && history.length === 0) {
    return (
      <div className="card">
        <div className="alert alert-error">{error}</div>
        <button type="button" className="btn btn-primary" onClick={() => loadData(selectedRoleId)}>
          Retry Loading Progress
        </button>
      </div>
    );
  }

  return (
    <div>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
        <div>
          <h1 style={{ margin: 0, color: 'var(--emerald-900)', fontSize: '1.45rem' }}>
            Adaptive Progress &amp; Readiness Dashboard
          </h1>
          <p style={{ margin: '0.25rem 0 0', color: 'var(--text-muted)', fontSize: '0.92rem' }}>
            Track previous vs current skill scores, practice evidence, newly demonstrated skills, and adaptive roadmap updates.
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.6rem', alignItems: 'center', flexWrap: 'wrap' }}>
          {roles.length > 0 && (
            <select
              className="input"
              style={{ width: 'auto', minWidth: 210 }}
              value={selectedRoleId}
              onChange={(e) => setSelectedRoleId(e.target.value)}
              aria-label="Filter progress by career role"
            >
              <option value="">Latest Active Role</option>
              {roles.map((r) => (
                <option key={r.id} value={r.id}>{r.title}</option>
              ))}
            </select>
          )}
          <Link to="/" className="btn btn-outline">
            Roles &amp; Skill Map
          </Link>
        </div>
      </div>

      {error && <div className="alert alert-error" style={{ marginTop: '1rem' }}>{error}</div>}
      {statusMessage && <div className="alert alert-success" style={{ marginTop: '1rem' }}>{statusMessage}</div>}

      {/* Adaptive Dashboard Section */}
      {dashboard && (
        <div style={{ marginTop: '1rem' }}>
          <div className="card" style={{ background: 'var(--emerald-900)', color: '#ffffff' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem' }}>
              <div>
                <div style={{ fontSize: '0.84rem', opacity: 0.88 }}>
                  {dashboard.roleTitle} · Attempt #{dashboard.currentAttemptNumber}
                  {dashboard.currentRoadmapVersion > 0 && ` · Roadmap v${dashboard.currentRoadmapVersion}`}
                </div>
                <h2 style={{ margin: '0.25rem 0', fontSize: '1.55rem' }}>
                  Current Readiness: {Number(dashboard.currentOverallScore).toFixed(1)}%
                  {dashboard.previousOverallScore !== null && (
                    <span style={{ fontSize: '0.95rem', marginLeft: '0.65rem', color: '#bbf7d0' }}>
                      ({Number(dashboard.overallScoreDelta) >= 0 ? '+' : ''}
                      {Number(dashboard.overallScoreDelta).toFixed(1)}% vs previous)
                    </span>
                  )}
                </h2>
                <div style={{ fontSize: '0.98rem', fontWeight: 600, color: '#bbf7d0' }}>
                  {dashboard.readinessLabel}
                </div>
              </div>

              <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={handleAdaptRoadmap}
                  disabled={adapting}
                >
                  {adapting
                    ? 'Evaluating Adaptation...'
                    : dashboard.adaptationNeeded
                      ? 'Update Adaptive Roadmap'
                      : 'Check Roadmap Alignment'}
                </button>
                <Link to={`/roadmap?roleId=${dashboard.roleId}`} className="btn btn-outline">
                  Open Roadmap
                </Link>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={handleRetake}
                  disabled={retaking}
                >
                  {retaking ? 'Starting...' : 'Retake Assessment'}
                </button>
              </div>
            </div>
          </div>

          <div className="grid-4" style={{ marginTop: '1rem' }}>
            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>Completed Roadmap Modules</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: 'var(--emerald-900)', margin: '0.2rem 0' }}>
                {dashboard.completedRoadmapModules} / {dashboard.totalRoadmapModules}
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                Total completed across history: {dashboard.totalCompletedModulesAcrossHistory}
              </div>
            </div>

            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>Remaining Learning Activities</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: 'var(--emerald-900)', margin: '0.2rem 0' }}>
                {dashboard.remainingRoadmapModules} modules
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                {dashboard.remainingExercises} exercises · {dashboard.remainingMiniProjects} mini-projects · {formatMinutes(dashboard.remainingEstimatedMinutes)}
              </div>
            </div>

            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>Newly Demonstrated Skills</div>
              <div style={{ fontSize: '1.05rem', fontWeight: 700, color: 'var(--status-demo-fg)', margin: '0.25rem 0' }}>
                {dashboard.newlyDemonstratedSkills.length > 0
                  ? dashboard.newlyDemonstratedSkills.join(', ')
                  : 'None newly promoted yet'}
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                Improved: {dashboard.improvedSkills.length > 0 ? dashboard.improvedSkills.join(', ') : '—'}
              </div>
            </div>

            <div className="card">
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>Adaptive Status &amp; Next Focus</div>
              <div style={{ fontSize: '0.92rem', fontWeight: 700, color: 'var(--emerald-900)', margin: '0.25rem 0' }}>
                {dashboard.adaptationNeeded ? 'Roadmap Adaptation Recommended' : 'Roadmap Aligned'}
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                Persistent gaps: {dashboard.persistentWeaknesses.length > 0 ? dashboard.persistentWeaknesses.join(', ') : 'None'}
                {dashboard.skillsReadyForReassessment.length > 0 && ` · Ready to retest: ${dashboard.skillsReadyForReassessment.join(', ')}`}
              </div>
            </div>
          </div>

          <div className="alert alert-info" style={{ marginTop: '0.75rem' }}>
            <strong>Adaptive Engine Analysis:</strong> {dashboard.adaptationSummary}
          </div>

          <div className="card" style={{ marginTop: '0.75rem' }}>
            <h2 style={{ marginTop: 0 }}>Previous vs Current Skill Comparison &amp; Recommendation Rationale</h2>
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Skill</th>
                    <th>Previous</th>
                    <th>Current</th>
                    <th>Improvement</th>
                    <th>Status</th>
                    <th>Practice Evidence</th>
                    <th>Adaptive Level</th>
                    <th>Why Recommendation Changed</th>
                  </tr>
                </thead>
                <tbody>
                  {dashboard.skills.map((s) => {
                    const delta = Number(s.scoreDelta);
                    return (
                      <tr key={s.skillId}>
                        <td><strong>{s.skillName}</strong></td>
                        <td>
                          {s.previousScorePercent !== null
                            ? `${Number(s.previousScorePercent).toFixed(0)}%`
                            : '—'}
                        </td>
                        <td><strong>{Number(s.currentScorePercent).toFixed(0)}%</strong></td>
                        <td>
                          {s.previousScorePercent !== null ? (
                            <span style={{ color: delta >= 0 ? 'var(--status-demo-fg)' : 'var(--danger-fg)', fontWeight: 700 }}>
                              {delta >= 0 ? `+${delta.toFixed(0)}%` : `${delta.toFixed(0)}%`}
                            </span>
                          ) : (
                            'Baseline'
                          )}
                        </td>
                        <td>
                          <ProficiencyBadge status={s.currentStatus} />
                          {s.newlyDemonstrated && (
                            <span className="badge badge-demonstrated" style={{ marginLeft: '0.35rem' }}>Newly Demonstrated</span>
                          )}
                          {s.newlyAssessed && (
                            <span className="badge badge-neutral" style={{ marginLeft: '0.35rem' }}>Newly Assessed</span>
                          )}
                        </td>
                        <td style={{ fontSize: '0.82rem' }}>
                          {s.practicePassedCount}/{s.practiceTotalCount} ex ({Number(s.practiceScorePercent).toFixed(0)}%)
                          {s.moduleCompleted && ' · Module Done'}
                        </td>
                        <td>
                          <div style={{ display: 'flex', gap: '0.3rem', flexWrap: 'wrap' }}>
                            <PriorityBadge priority={s.targetPriority} />
                            <DifficultyBadge difficulty={s.targetDifficulty} label={s.targetDifficultyLabel} />
                          </div>
                        </td>
                        <td style={{ fontSize: '0.82rem', maxWidth: 280 }}>{s.changeReason}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* Attempt History */}
      <div style={{ marginTop: '1.25rem' }}>
        <h2 style={{ margin: '0 0 0.5rem', color: 'var(--emerald-900)' }}>Numbered Assessment History</h2>
        {history.length === 0 ? (
          <div className="card">
            <p style={{ margin: 0, color: 'var(--text-muted)' }}>
              No completed assessments yet. Start your first assessment from the Roles &amp; Skill Map page to generate your baseline skill profile.
            </p>
          </div>
        ) : (
          history.map((item) => {
            const delta = Number(item.scoreDelta);
            return (
              <div key={item.attemptId} className="card" style={{ marginTop: '0.85rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
                  <div>
                    <h3 style={{ margin: 0, fontSize: '1.1rem' }}>
                      Attempt #{item.attemptNumber} — {item.roleTitle}
                    </h3>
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
                    <Link to={`/attempts/${item.attemptId}/roadmap`} className="btn btn-outline btn-sm">
                      View Roadmap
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
    </div>
  );
}
