import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { PriorityBadge, SkillMatchBadge } from '../components/StatusBadge';

const SAMPLE_JD = `Company: Acme Cloud Systems
Role: Java Developer Intern
Experience: 0-1 years / Final-year CS student

Responsibilities:
- Build and maintain RESTful backend endpoints using Java and Spring Boot.
- Write reliable SQL queries against PostgreSQL schemas.
- Collaborate using Git and write automated JUnit unit tests.

Required Skills:
- Java and Object-Oriented Programming (OOP)
- Spring Boot and REST APIs
- PostgreSQL / SQL querying
- Git version control and unit testing

Preferred Skills:
- Docker basics and Data Structures`;

export default function JobAnalyzerPage() {
  const [jobDescription, setJobDescription] = useState('');
  const [roles, setRoles] = useState([]);
  const [selectedRoleId, setSelectedRoleId] = useState('');
  const [history, setHistory] = useState([]);
  const [result, setResult] = useState(null);

  const [loadingHistory, setLoadingHistory] = useState(true);
  const [analyzing, setAnalyzing] = useState(false);
  const [deletingId, setDeletingId] = useState(null);
  const [error, setError] = useState('');

  const loadHistory = async () => {
    setLoadingHistory(true);
    try {
      const [list, allRoles] = await Promise.all([
        api.listJobAnalyses(),
        api.listRoles().catch(() => []),
      ]);
      setHistory(list);
      setRoles(allRoles);
      if (list.length > 0 && !result) {
        const latestDetail = await api.getJobAnalysis(list[0].id);
        setResult(latestDetail);
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoadingHistory(false);
    }
  };

  useEffect(() => {
    loadHistory();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleAnalyze = async (e) => {
    e.preventDefault();
    const trimmed = jobDescription.trim();
    if (trimmed.length < 20) {
      setError('Paste at least 20 characters of a job description.');
      return;
    }

    setAnalyzing(true);
    setError('');
    try {
      const analyzed = await api.analyzeJobDescription({
        jobDescription: trimmed,
        targetRoleId: selectedRoleId ? Number(selectedRoleId) : null,
      });
      setResult(analyzed);
      const updatedList = await api.listJobAnalyses();
      setHistory(updatedList);
    } catch (err) {
      setError(err.message);
    } finally {
      setAnalyzing(false);
    }
  };

  const handleLoadSaved = async (analysisId) => {
    setError('');
    try {
      const detail = await api.getJobAnalysis(analysisId);
      setResult(detail);
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDeleteSaved = async (analysisId, e) => {
    e.stopPropagation();
    setDeletingId(analysisId);
    setError('');
    try {
      await api.deleteJobAnalysis(analysisId);
      const next = history.filter((h) => h.id !== analysisId);
      setHistory(next);
      if (result?.id === analysisId) {
        if (next.length > 0) {
          const fallbackDetail = await api.getJobAnalysis(next[0].id);
          setResult(fallbackDetail);
        } else {
          setResult(null);
        }
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <div>
      <div className="card">
        <h1 className="page-title" style={{ marginBottom: '0.35rem' }}>
          Job Description Analyzer
        </h1>
        <p style={{ color: 'var(--text-muted)', marginTop: 0 }}>
          Paste a real company job description to compare its requirements strictly against your verified platform assessment evidence. External websites are never scraped; only pasted text is analyzed.
        </p>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleAnalyze}>
          <div className="grid-2" style={{ alignItems: 'end', marginBottom: '0.75rem' }}>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label htmlFor="jd-role-select">Compare General Career Score Against Role (optional)</label>
              <select
                id="jd-role-select"
                className="select"
                value={selectedRoleId}
                onChange={(e) => setSelectedRoleId(e.target.value)}
              >
                <option value="">Auto-detect Latest Assessed Role</option>
                {roles.map((r) => (
                  <option key={r.id} value={r.id}>{r.title}</option>
                ))}
              </select>
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setJobDescription(SAMPLE_JD)}
              >
                Fill Example JD
              </button>
            </div>
          </div>

          <div className="form-group">
            <label htmlFor="jd-textarea">Paste Full Job Description Text</label>
            <textarea
              id="jd-textarea"
              className="textarea"
              rows={8}
              placeholder="Paste the job title, company name, responsibilities, required skills, preferred qualifications, and tools..."
              value={jobDescription}
              onChange={(e) => setJobDescription(e.target.value)}
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={analyzing}>
            {analyzing ? 'Analyzing Job Requirements...' : 'Analyze Job Description'}
          </button>
        </form>
      </div>

      {/* Results Dashboard */}
      {result && (
        <div style={{ marginTop: '1.25rem' }}>
          {/* Job-Specific vs General Career Readiness Banner */}
          <div className="card" style={{ background: 'var(--emerald-900)', color: '#ffffff' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem' }}>
              <div>
                <div style={{ fontSize: '0.84rem', opacity: 0.88 }}>
                  {result.companyName ? `${result.companyName} · ` : ''}
                  {result.experienceExpectations || 'Experience not specified'} · Source: {result.analysisSource}
                </div>
                <h2 style={{ margin: '0.25rem 0', fontSize: '1.55rem' }}>{result.jobTitle}</h2>
                <div style={{ fontSize: '0.96rem', fontWeight: 600, color: '#bbf7d0' }}>
                  {result.jobReadinessLabel} · Requirement Coverage: {Number(result.requirementCoveragePercent).toFixed(1)}% ({result.demonstratedCount}/{result.totalRequirements} Demonstrated)
                </div>
              </div>

              <div style={{ display: 'flex', gap: '0.85rem', flexWrap: 'wrap' }}>
                <div style={{ background: 'rgba(255,255,255,0.12)', padding: '0.65rem 0.9rem', borderRadius: 8, textAlign: 'right' }}>
                  <div style={{ fontSize: '0.75rem', opacity: 0.85 }}>Job-Specific Readiness</div>
                  <div style={{ fontSize: '1.45rem', fontWeight: 700 }}>{Number(result.jobReadinessScore).toFixed(1)}%</div>
                </div>
                <div style={{ background: 'rgba(255,255,255,0.08)', padding: '0.65rem 0.9rem', borderRadius: 8, textAlign: 'right' }}>
                  <div style={{ fontSize: '0.75rem', opacity: 0.85 }}>
                    General Readiness ({result.generalReadinessRoleTitle || 'No Attempt Yet'})
                  </div>
                  <div style={{ fontSize: '1.45rem', fontWeight: 700 }}>
                    {result.generalReadinessScore !== null ? `${Number(result.generalReadinessScore).toFixed(1)}%` : '—'}
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div className="alert alert-info" style={{ marginTop: '0.85rem' }}>
            <div><strong>Transparent Score Calculation:</strong> {result.calculationBreakdown}</div>
            <div style={{ fontSize: '0.82rem', marginTop: '0.3rem', color: 'var(--text-muted)' }}>
              Formula: {result.calculationFormula}
            </div>
          </div>

          {/* Skill Classification Overview Cards */}
          <div className="grid-4" style={{ marginTop: '0.85rem' }}>
            <div className="card">
              <div style={{ color: 'var(--status-demo-fg)', fontWeight: 700 }}>
                Matching Demonstrated ({result.demonstratedCount})
              </div>
              <div style={{ fontSize: '0.86rem', color: 'var(--text-muted)', marginTop: '0.3rem' }}>
                {result.matchingDemonstratedSkills.length > 0
                  ? result.matchingDemonstratedSkills.join(', ')
                  : 'None verified yet'}
              </div>
            </div>

            <div className="card">
              <div style={{ color: 'var(--status-gap-fg)', fontWeight: 700 }}>
                Weak Skills ({result.needsImprovementCount})
              </div>
              <div style={{ fontSize: '0.86rem', color: 'var(--text-muted)', marginTop: '0.3rem' }}>
                {result.weakSkills.length > 0 ? result.weakSkills.join(', ') : 'None'}
              </div>
            </div>

            <div className="card">
              <div style={{ color: 'var(--danger-fg)', fontWeight: 700 }}>
                Missing / Unverified ({result.untestedCount + result.notYetEvaluatedCount})
              </div>
              <div style={{ fontSize: '0.86rem', color: 'var(--text-muted)', marginTop: '0.3rem' }}>
                {result.missingSkills.length > 0 ? result.missingSkills.join(', ') : 'None'}
              </div>
            </div>

            <div className="card">
              <div style={{ color: 'var(--emerald-900)', fontWeight: 700 }}>
                Tools &amp; Tech ({result.toolsAndTechnologies.length})
              </div>
              <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: '0.3rem' }}>
                {result.toolsAndTechnologies.length > 0 ? result.toolsAndTechnologies.join(', ') : '—'}
              </div>
            </div>
          </div>

          {/* Skill Comparison Table */}
          <div className="card" style={{ marginTop: '0.85rem' }}>
            <h3 style={{ marginTop: 0 }}>Evidence-Based Requirement Comparison</h3>
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Requirement</th>
                    <th>Level</th>
                    <th>Platform Skill Match</th>
                    <th>Classification</th>
                    <th>Verified Score</th>
                    <th>Weight</th>
                    <th>Evidence Basis</th>
                  </tr>
                </thead>
                <tbody>
                  {result.comparisons.map((c) => (
                    <tr key={c.id || c.skillName}>
                      <td><strong>{c.skillName}</strong></td>
                      <td>
                        <span className={`badge ${c.requirementType === 'REQUIRED' ? 'badge-neutral' : 'badge-untested'}`}>
                          {c.requirementType}
                        </span>
                      </td>
                      <td>{c.matchedSkillName || 'Unmapped skill'}</td>
                      <td><SkillMatchBadge status={c.matchStatus} /></td>
                      <td>
                        {c.assessmentScorePercent !== null ? `${Number(c.assessmentScorePercent).toFixed(0)}%` : '0%'}
                      </td>
                      <td>{Number(c.requirementWeight).toFixed(1)}x</td>
                      <td style={{ fontSize: '0.83rem' }}>{c.evidenceNote}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Priority Recommendations + Roadmap Modifications + Responsibilities */}
          <div className="grid-2" style={{ marginTop: '0.85rem' }}>
            <div className="card">
              <h3 style={{ marginTop: 0 }}>Priority Learning Recommendations</h3>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.55rem' }}>
                {result.priorityRecommendations.map((rec, i) => (
                  <div key={i} style={{ padding: '0.65rem', border: '1px solid var(--border-color)', borderRadius: 8, background: '#fafcfb' }}>
                    <div style={{ display: 'flex', gap: '0.4rem', alignItems: 'center', marginBottom: '0.25rem', flexWrap: 'wrap' }}>
                      <PriorityBadge priority={rec.priority} />
                      <SkillMatchBadge status={rec.currentStatus} />
                      <strong>{rec.actionTitle}</strong>
                    </div>
                    <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)' }}>{rec.rationale}</div>
                  </div>
                ))}
              </div>
            </div>

            <div className="card">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.65rem' }}>
                <h3 style={{ margin: 0 }}>Suggested Roadmap Modifications</h3>
                <Link to="/roadmap" className="btn btn-secondary btn-sm">Open Learning Roadmap</Link>
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.55rem' }}>
                {result.suggestedRoadmapModifications.map((mod, i) => (
                  <div key={i} style={{ padding: '0.65rem', border: '1px solid var(--border-color)', borderRadius: 8, background: '#fafcfb' }}>
                    <div style={{ display: 'flex', gap: '0.4rem', alignItems: 'center', marginBottom: '0.25rem', flexWrap: 'wrap' }}>
                      <span className="badge badge-neutral">{mod.actionType}</span>
                      <PriorityBadge priority={mod.suggestedPriority} />
                      <strong>{mod.skillName}</strong>
                    </div>
                    <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)' }}>{mod.reason}</div>
                  </div>
                ))}
              </div>

              {result.responsibilities && result.responsibilities.length > 0 && (
                <div style={{ marginTop: '0.9rem', paddingTop: '0.75rem', borderTop: '1px solid var(--border-color)' }}>
                  <strong style={{ fontSize: '0.9rem', color: 'var(--emerald-900)' }}>Extracted Responsibilities</strong>
                  <ul style={{ margin: '0.35rem 0 0', paddingLeft: '1.25rem', fontSize: '0.84rem' }}>
                    {result.responsibilities.map((r, i) => <li key={i}>{r}</li>)}
                  </ul>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Saved Job Analyses History */}
      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Your Saved Job Description Analyses</h3>
        {loadingHistory ? (
          <p style={{ color: 'var(--text-muted)', margin: 0 }}>Loading saved analyses...</p>
        ) : history.length === 0 ? (
          <p style={{ color: 'var(--text-muted)', margin: 0 }}>No saved job description analyses yet.</p>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
            {history.map((item) => (
              <div
                key={item.id}
                onClick={() => handleLoadSaved(item.id)}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  padding: '0.6rem 0.85rem',
                  borderRadius: 8,
                  border: result?.id === item.id ? '2px solid var(--emerald-900)' : '1px solid var(--border-color)',
                  background: result?.id === item.id ? 'var(--emerald-100)' : '#ffffff',
                  cursor: 'pointer',
                  gap: '0.5rem',
                  flexWrap: 'wrap',
                }}
              >
                <div>
                  <strong>{item.jobTitle}</strong>
                  {item.companyName && <span style={{ color: 'var(--text-muted)' }}> · {item.companyName}</span>}
                  <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                    Job Fit: <strong>{Number(item.jobReadinessScore).toFixed(1)}%</strong> · Coverage: {Number(item.requirementCoveragePercent).toFixed(0)}% · {new Date(item.createdAt).toLocaleString()}
                  </div>
                </div>

                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  onClick={(e) => handleDeleteSaved(item.id, e)}
                  disabled={deletingId === item.id}
                >
                  {deletingId === item.id ? 'Deleting...' : 'Delete'}
                </button>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
