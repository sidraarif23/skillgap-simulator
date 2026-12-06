import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { DifficultyBadge, ProficiencyBadge, QuestionTypeBadge } from '../components/StatusBadge';

export default function ReportPage() {
  const { attemptId } = useParams();
  const navigate = useNavigate();

  const [report, setReport] = useState(null);
  const [schemaInfo, setSchemaInfo] = useState(null);
  const [openRecId, setOpenRecId] = useState(null);
  const [practiceAnswers, setPracticeAnswers] = useState({});
  const [practiceFeedback, setPracticeFeedback] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    Promise.all([
      api.getAttemptReport(attemptId),
      api.getSqlSandboxSchema().catch(() => null),
    ])
      .then(([data, schema]) => {
        if (!active) return;
        setReport(data);
        setSchemaInfo(schema);
        const defaults = {};
        data.recommendations.forEach((rec) => {
          if (rec.practiceQuestion && rec.practiceQuestion.questionType !== 'CONCEPT_CHECK') {
            defaults[rec.id] = rec.practiceQuestion.starterCode || '';
          }
        });
        setPracticeAnswers(defaults);
      })
      .catch((err) => { if (active) setError(err.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [attemptId]);

  const handlePracticeSubmit = async (recId) => {
    const answer = (practiceAnswers[recId] || '').trim();
    if (!answer) return;
    try {
      const res = await api.submitPracticeRecommendation(recId, answer);
      setPracticeFeedback((prev) => ({ ...prev, [recId]: res }));
      if (res.recommendationCompleted) {
        setReport((prev) => ({
          ...prev,
          recommendations: prev.recommendations.map((r) =>
            r.id === recId ? { ...r, completed: true } : r
          ),
        }));
      }
    } catch (err) {
      setError(err.message);
    }
  };

  const handleRetake = async () => {
    if (!report) return;
    const nextAttempt = await api.startAttempt(report.roleId);
    navigate(`/attempts/${nextAttempt.attemptId}`);
  };

  if (loading) return <div className="card">Loading skill profile report...</div>;
  if (error) return <div className="alert alert-error">{error}</div>;
  if (!report) return null;

  const demonstrated = report.skillProfile.filter((s) => s.proficiencyStatus === 'DEMONSTRATED');
  const needsImprovement = report.skillProfile.filter((s) => s.proficiencyStatus === 'NEEDS_IMPROVEMENT');
  const untested = report.skillProfile.filter((s) => s.proficiencyStatus === 'UNTESTED');

  return (
    <div>
      <div className="card" style={{ background: 'var(--emerald-900)', color: '#ffffff' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div>
            <div style={{ fontSize: '0.85rem', opacity: 0.85 }}>
              {report.roleTitle} · Attempt #{report.attemptNumber}
            </div>
            <h1 style={{ margin: '0.25rem 0', fontSize: '1.7rem' }}>
              Readiness Score: {Number(report.overallScore).toFixed(1)}%
            </h1>
            <div style={{ fontSize: '1rem', fontWeight: 600, color: '#bbf7d0' }}>
              {report.readinessLabel}
            </div>
          </div>

          <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
            <Link to={`/attempts/${report.attemptId}/roadmap`} className="btn btn-secondary">
              View Personalized Roadmap
            </Link>
            <Link to="/progress" className="btn btn-outline">
              View Progress History
            </Link>
            <button type="button" className="btn btn-outline" onClick={handleRetake}>
              Retake Assessment
            </button>
          </div>
        </div>
      </div>

      <div className="grid-3" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '1rem', marginTop: '1rem' }}>
        <div className="card">
          <div style={{ color: 'var(--status-demo-fg)', fontWeight: 700 }}>Demonstrated ({demonstrated.length})</div>
          <div style={{ fontSize: '0.88rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>
            {demonstrated.length ? demonstrated.map((s) => s.skillName).join(', ') : 'None yet'}
          </div>
        </div>
        <div className="card">
          <div style={{ color: 'var(--status-gap-fg)', fontWeight: 700 }}>Needs Improvement ({needsImprovement.length})</div>
          <div style={{ fontSize: '0.88rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>
            {needsImprovement.length ? needsImprovement.map((s) => s.skillName).join(', ') : 'None'}
          </div>
        </div>
        <div className="card">
          <div style={{ color: 'var(--status-untested-fg)', fontWeight: 700 }}>Untested ({untested.length})</div>
          <div style={{ fontSize: '0.88rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>
            {untested.length ? untested.map((s) => s.skillName).join(', ') : 'All skills tested'}
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: '1rem' }}>
        <h2 style={{ marginTop: 0 }}>Evidence-Based Skill Profile</h2>
        <div className="grid-2">
          {report.skillProfile.map((skill) => (
            <div
              key={skill.skillId}
              style={{
                border: '1px solid var(--border-color)',
                borderRadius: 8,
                padding: '1rem',
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
                <strong>{skill.skillName}</strong>
                <ProficiencyBadge status={skill.proficiencyStatus} />
              </div>
              <div className="progress-track" style={{ marginBottom: '0.5rem' }}>
                <div className="progress-fill" style={{ width: `${Math.min(100, Number(skill.percentage))}%` }} />
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem', color: 'var(--text-muted)' }}>
                <span>
                  Score: <strong>{Number(skill.earnedScore)} / {Number(skill.maxScore)}</strong> ({Number(skill.percentage)}%)
                </span>
                <span>
                  Tasks: {skill.questionsAttempted} / {skill.questionsTotal} · Target {Number(skill.demonstratedThreshold)}%
                </span>
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="card" style={{ marginTop: '1rem' }}>
        <h2 style={{ marginTop: 0 }}>Targeted Practice Recommendations</h2>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', marginTop: 0 }}>
          Practice drills prioritized from your gaps and untested skills. Solve them right here to reinforce weak areas before retaking.
        </p>

        {report.recommendations.map((rec) => {
          const isOpen = openRecId === rec.id;
          const q = rec.practiceQuestion;
          const fb = practiceFeedback[rec.id];

          return (
            <div
              key={rec.id}
              style={{
                border: '1px solid var(--border-color)',
                borderRadius: 8,
                padding: '0.95rem',
                marginBottom: '0.75rem',
                background: rec.completed ? '#f6fbf9' : '#ffffff',
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span className={`badge ${rec.priority === 'HIGH' ? 'badge-needs-improvement' : rec.priority === 'MEDIUM' ? 'badge-untested' : 'badge-demonstrated'}`}>
                    {rec.priority} PRIORITY
                  </span>
                  <strong>{rec.skillName}</strong>
                  {q && <QuestionTypeBadge type={q.questionType} />}
                  {rec.completed && <span className="badge badge-demonstrated">Practice Completed</span>}
                </div>
                {q && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setOpenRecId(isOpen ? null : rec.id)}
                  >
                    {isOpen ? 'Hide Drill' : 'Practice Now'}
                  </button>
                )}
              </div>
              <p style={{ margin: '0.45rem 0 0', fontSize: '0.9rem', color: 'var(--text-muted)' }}>
                {rec.reason}
              </p>

              {isOpen && q && (
                <div style={{ marginTop: '0.9rem', paddingTop: '0.9rem', borderTop: '1px solid var(--border-color)' }}>
                  <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', marginBottom: '0.45rem' }}>
                    <QuestionTypeBadge type={q.questionType} />
                    <DifficultyBadge difficulty={q.difficulty} label={q.difficultyLabel} />
                  </div>
                  <h4 style={{ margin: '0 0 0.35rem' }}>{q.title}</h4>
                  <p style={{ margin: '0 0 0.7rem', fontSize: '0.92rem' }}>{q.prompt}</p>
                  {q.instructions && (
                    <div className="alert alert-info" style={{ fontSize: '0.84rem', marginBottom: '0.65rem' }}>
                      <strong>Instructions:</strong> {q.instructions}
                    </div>
                  )}
                  {q.questionType === 'SQL_TASK' && schemaInfo?.tables && (
                    <div className="alert alert-info" style={{ fontSize: '0.82rem', marginBottom: '0.65rem' }}>
                      <strong>SQL Sandbox Tables:</strong>{' '}
                      {schemaInfo.tables.map((t) => `${t.name}(${t.columns.join(', ')})`).join(' · ')}
                    </div>
                  )}

                  {q.questionType === 'CONCEPT_CHECK' ? (
                    <div>
                      {q.options.map((opt) => (
                        <label key={opt.key} className={`option-card ${practiceAnswers[rec.id] === opt.key ? 'selected' : ''}`}>
                          <input
                            type="radio"
                            name={`rec-${rec.id}`}
                            value={opt.key}
                            checked={practiceAnswers[rec.id] === opt.key}
                            onChange={() => setPracticeAnswers((p) => ({ ...p, [rec.id]: opt.key }))}
                          />
                          <span><strong>{opt.key}.</strong> {opt.text}</span>
                        </label>
                      ))}
                    </div>
                  ) : (
                    <textarea
                      className="code-editor"
                      style={{ minHeight: 150 }}
                      value={practiceAnswers[rec.id] || ''}
                      onChange={(e) => setPracticeAnswers((p) => ({ ...p, [rec.id]: e.target.value }))}
                      spellCheck={false}
                    />
                  )}

                  <div style={{ marginTop: '0.75rem' }}>
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => handlePracticeSubmit(rec.id)}
                    >
                      Check Practice Solution
                    </button>
                  </div>

                  {fb && (
                    <div className={`alert ${fb.correct ? 'alert-success' : 'alert-info'}`} style={{ marginTop: '0.75rem', marginBottom: 0 }}>
                      <strong>{fb.correct ? 'Passed!' : 'Keep practicing:'}</strong> {fb.feedback}
                    </div>
                  )}
                </div>
              )}
            </div>
          );
        })}
      </div>

      <div className="card" style={{ marginTop: '1rem' }}>
        <h2 style={{ marginTop: 0 }}>Task-by-Task Evidence Log</h2>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Skill</th>
                <th>Task</th>
                <th>Type</th>
                <th>Score</th>
                <th>Evaluation Evidence</th>
              </tr>
            </thead>
            <tbody>
              {report.questionEvidence.map((item) => (
                <tr key={item.questionId}>
                  <td>{item.skillName}</td>
                  <td><strong>{item.title}</strong></td>
                  <td><QuestionTypeBadge type={item.questionType} /></td>
                  <td>{Number(item.earnedScore)} / {Number(item.maxScore)}</td>
                  <td style={{ fontSize: '0.85rem' }}>{item.feedback}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
