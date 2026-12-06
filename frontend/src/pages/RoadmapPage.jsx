import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { api } from '../api/client';
import {
  DifficultyBadge,
  ModuleStatusBadge,
  PriorityBadge,
  ProficiencyBadge,
  QuestionTypeBadge,
} from '../components/StatusBadge';

function formatDuration(minutes) {
  const mins = Number(minutes) || 0;
  if (mins < 60) return `${mins} min`;
  const hrs = Math.floor(mins / 60);
  const rem = mins % 60;
  return rem === 0 ? `${hrs} hr` : `${hrs} hr ${rem} min`;
}

function formatSeconds(seconds) {
  const total = Number(seconds) || 0;
  if (total < 60) return `${total}s`;
  const mins = Math.floor(total / 60);
  const secs = total % 60;
  return mins < 60
    ? `${mins}m ${secs}s`
    : `${Math.floor(mins / 60)}h ${mins % 60}m`;
}

function formatResourceType(type) {
  return (type || 'RESOURCE')
    .toLowerCase()
    .replace(/_/g, ' ')
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

export default function RoadmapPage() {
  const { attemptId } = useParams();
  const [searchParams] = useSearchParams();
  const roleIdParam = searchParams.get('roleId');
  const navigate = useNavigate();

  const [roadmap, setRoadmap] = useState(null);
  const [schemaInfo, setSchemaInfo] = useState(null);
  const [expandedModuleIds, setExpandedModuleIds] = useState({});
  const [activeTabs, setActiveTabs] = useState({});
  const [openHints, setOpenHints] = useState({});
  const [exerciseAnswers, setExerciseAnswers] = useState({});
  const [projectDrafts, setProjectDrafts] = useState({});
  const [draftChecklists, setDraftChecklists] = useState({});
  const [draftNotes, setDraftNotes] = useState({});

  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [busyAction, setBusyAction] = useState('');
  const [error, setError] = useState('');
  const [statusMessage, setStatusMessage] = useState('');

  // Track reliable elapsed active interaction seconds per module
  const moduleOpenedAtRef = useRef({});

  const syncDraftState = (data) => {
    setRoadmap(data);
    const nextChecklists = {};
    const nextNotes = {};
    const nextExerciseAns = {};
    const nextProjects = {};
    const nextExpanded = {};

    (data?.modules || []).forEach((m, idx) => {
      nextChecklists[m.id] = m.completedCriteriaKeys || [];
      nextNotes[m.id] = m.assignmentNotes || '';
      if (idx === 0) {
        nextExpanded[m.id] = true;
      }
      (m.interactiveExercises || []).forEach((ex) => {
        nextExerciseAns[ex.id] = ex.submittedAnswer ?? ex.starterCode ?? '';
      });
      if (m.miniProject) {
        nextProjects[m.miniProject.id] = {
          submissionText: m.miniProject.submissionText || '',
          artifactUrl: m.miniProject.artifactUrl || '',
        };
      }
    });

    setDraftChecklists(nextChecklists);
    setDraftNotes(nextNotes);
    setExerciseAnswers((prev) => ({ ...nextExerciseAns, ...prev }));
    setProjectDrafts((prev) => ({ ...nextProjects, ...prev }));
    setExpandedModuleIds((prev) => (Object.keys(prev).length > 0 ? prev : nextExpanded));
  };

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');

    const loader = attemptId
      ? api.getRoadmapForAttempt(attemptId)
      : api.getCurrentRoadmap(roleIdParam || null);

    Promise.all([loader, api.getSqlSandboxSchema().catch(() => null)])
      .then(([data, schema]) => {
        if (!active) return;
        syncDraftState(data);
        setSchemaInfo(schema);
        if (data?.modules?.[0]) {
          moduleOpenedAtRef.current[data.modules[0].id] = Date.now();
        }
      })
      .catch((err) => {
        if (!active) return;
        setError(err.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [attemptId, roleIdParam]);

  const consumeElapsedSeconds = (moduleId) => {
    const start = moduleOpenedAtRef.current[moduleId];
    const now = Date.now();
    moduleOpenedAtRef.current[moduleId] = now;
    if (!start) return 0;
    const elapsed = Math.round((now - start) / 1000);
    return Math.max(1, Math.min(1800, elapsed));
  };

  const handleToggleModule = async (mod) => {
    const willOpen = !expandedModuleIds[mod.id];
    setExpandedModuleIds((prev) => ({ ...prev, [mod.id]: willOpen }));

    if (willOpen) {
      moduleOpenedAtRef.current[mod.id] = Date.now();
      if (mod.status === 'NOT_STARTED') {
        try {
          // Records startedAt and moves to IN_PROGRESS, NEVER auto-completes on open
          const updated = await api.startModule(mod.id);
          syncDraftState(updated);
        } catch {
          // Non-fatal UI start trace
        }
      }
    }
  };

  const handleRegenerate = async () => {
    if (!roadmap) return;
    setGenerating(true);
    setError('');
    setStatusMessage('');
    try {
      const updated = await api.generateRoadmap({
        roleId: roadmap.roleId,
        attemptId: roadmap.attemptId,
      });
      syncDraftState(updated);
      setStatusMessage(`Generated personalized Roadmap v${updated.versionNumber} with updated resources & activities.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setGenerating(false);
    }
  };

  const handleLoadVersion = async (roadmapId) => {
    setLoading(true);
    setError('');
    setStatusMessage('');
    try {
      const data = await api.getRoadmapById(roadmapId);
      syncDraftState(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleMarkResourceStudied = async (mod, res) => {
    setBusyAction(`res-${res.id}`);
    setError('');
    setStatusMessage('');
    try {
      const delta = consumeElapsedSeconds(mod.id);
      const updated = await api.markResourceStudied(mod.id, res.id, {
        studied: !res.studied,
        timeSpentSeconds: delta,
      });
      syncDraftState(updated);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyAction('');
    }
  };

  const handleSubmitExercise = async (mod, ex) => {
    const answer = (exerciseAnswers[ex.id] || '').trim();
    if (!answer) {
      setError(`Enter a solution for "${ex.title}" before submitting.`);
      return;
    }
    setBusyAction(`ex-${ex.id}`);
    setError('');
    setStatusMessage('');
    try {
      const delta = consumeElapsedSeconds(mod.id);
      const updated = await api.submitRoadmapExercise(ex.id, {
        submittedAnswer: answer,
        timeSpentSeconds: delta,
      });
      syncDraftState(updated);
      setStatusMessage(`Evaluated "${ex.title}" — check immediate feedback below.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyAction('');
    }
  };

  const handleSubmitMiniProject = async (mod, proj) => {
    const draft = projectDrafts[proj.id] || {};
    const text = (draft.submissionText || '').trim();
    if (!text) {
      setError(`Enter your implementation notes/solution for "${proj.title}".`);
      return;
    }
    setBusyAction(`proj-${proj.id}`);
    setError('');
    setStatusMessage('');
    try {
      const delta = consumeElapsedSeconds(mod.id);
      const updated = await api.submitMiniProject(proj.id, {
        submissionText: text,
        artifactUrl: (draft.artifactUrl || '').trim() || null,
        timeSpentSeconds: delta,
      });
      syncDraftState(updated);
      setStatusMessage(`Evaluated mini-project "${proj.title}".`);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyAction('');
    }
  };

  const handleAdaptCheck = async () => {
    if (!roadmap) return;
    setGenerating(true);
    setError('');
    setStatusMessage('');
    try {
      const res = await api.adaptRoadmap({ roleId: roadmap.roleId, force: false });
      syncDraftState(res.roadmap);
      setStatusMessage(
        res.adapted
          ? `Roadmap adapted to v${res.roadmap.versionNumber}: ${res.reason}`
          : res.reason
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setGenerating(false);
    }
  };

  const handleToggleCriterion = (moduleId, criterionKey) => {
    setDraftChecklists((prev) => {
      const current = prev[moduleId] || [];
      const exists = current.includes(criterionKey);
      const next = exists ? current.filter((k) => k !== criterionKey) : [...current, criterionKey];
      return { ...prev, [moduleId]: next };
    });
  };

  const handleSaveProgress = async (mod) => {
    setBusyAction(`save-${mod.id}`);
    setError('');
    setStatusMessage('');
    try {
      const updated = await api.updateModuleChecklist(mod.id, {
        completedCriteriaKeys: draftChecklists[mod.id] || [],
        assignmentNotes: draftNotes[mod.id] || '',
      });
      syncDraftState(updated);
      setStatusMessage(`Saved progress for "${mod.title}".`);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyAction('');
    }
  };

  const handleCompleteModule = async (mod) => {
    setBusyAction(`complete-${mod.id}`);
    setError('');
    setStatusMessage('');
    try {
      await api.updateModuleChecklist(mod.id, {
        completedCriteriaKeys: draftChecklists[mod.id] || [],
        assignmentNotes: draftNotes[mod.id] || '',
      });
      const updated = await api.completeModule(mod.id, {
        assignmentNotes: draftNotes[mod.id] || '',
      });
      syncDraftState(updated);
      setStatusMessage(`Module "${mod.title}" passed all verification gates and is marked completed!`);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyAction('');
    }
  };

  if (loading) {
    return <div className="card">Loading personalized learning roadmap &amp; activities...</div>;
  }

  if (!roadmap) {
    return (
      <div className="card">
        <h1 className="page-title" style={{ marginBottom: '0.4rem' }}>Personalized Learning Roadmap</h1>
        {error && <div className="alert alert-info">{error}</div>}
        <p style={{ color: 'var(--text-muted)' }}>
          Complete an assessment for any career role to unlock your interactive learning roadmap, hands-on exercises, and mini-projects.
        </p>
        <Link to="/" className="btn btn-primary">
          Choose Career Role &amp; Start Assessment
        </Link>
      </div>
    );
  }

  return (
    <div>
      {/* Hero Summary */}
      <div className="card" style={{ background: 'var(--emerald-900)', color: '#ffffff' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem' }}>
          <div style={{ maxWidth: 740 }}>
            <div style={{ fontSize: '0.84rem', opacity: 0.88 }}>
              {roadmap.roleTitle} · Attempt #{roadmap.attemptNumber} ({Number(roadmap.attemptOverallScore).toFixed(1)}%) · Version v{roadmap.versionNumber}
            </div>
            <h1 style={{ margin: '0.25rem 0', fontSize: '1.65rem' }}>{roadmap.title}</h1>
            <p style={{ margin: '0.35rem 0 0.75rem', opacity: 0.92, fontSize: '0.94rem' }}>
              {roadmap.summary}
            </p>
            <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
              <span className="badge badge-neutral">
                Est. Total: {formatDuration(roadmap.totalEstimatedMinutes)}
              </span>
              <span className="badge badge-neutral">
                Remaining: {formatDuration(roadmap.remainingEstimatedMinutes)}
              </span>
              <span className="badge badge-neutral">
                Time Logged: {formatSeconds(roadmap.totalTimeSpentSeconds)}
              </span>
              <span className="badge badge-neutral">
                Source: {roadmap.generationSource} ({roadmap.aiModel})
              </span>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={handleAdaptCheck}
              disabled={generating}
            >
              {generating ? 'Evaluating...' : 'Check Adaptive Update'}
            </button>
            <button
              type="button"
              className="btn btn-outline"
              onClick={handleRegenerate}
              disabled={generating}
            >
              Regenerate Version
            </button>
            <Link to={`/attempts/${roadmap.attemptId}/report`} className="btn btn-outline">
              Skill Gap Report
            </Link>
            <Link to="/progress" className="btn btn-outline">
              Progress Dashboard
            </Link>
          </div>
        </div>
      </div>

      {error && <div className="alert alert-error" style={{ marginTop: '1rem' }}>{error}</div>}
      {statusMessage && <div className="alert alert-success" style={{ marginTop: '1rem' }}>{statusMessage}</div>}

      {roadmap.adaptationChanges && roadmap.adaptationChanges.length > 0 && (
        <div className="alert alert-info" style={{ marginTop: '1rem', marginBottom: 0 }}>
          <strong>Why This Roadmap Adapted (v{roadmap.versionNumber}):</strong>
          <ul style={{ margin: '0.35rem 0 0', paddingLeft: '1.2rem', fontSize: '0.88rem' }}>
            {roadmap.adaptationChanges.map((change, idx) => (
              <li key={idx}>{change}</li>
            ))}
          </ul>
        </div>
      )}

      {/* Progress & Telemetry Summary */}
      <div className="grid-2" style={{ marginTop: '1rem' }}>
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
            <h2 style={{ margin: 0, fontSize: '1.1rem' }}>Learning Activity &amp; Module Progress</h2>
            <strong style={{ color: 'var(--emerald-900)', fontSize: '1.05rem' }}>
              {roadmap.overallProgressPercent}% ({roadmap.completedModules}/{roadmap.totalModules} modules)
            </strong>
          </div>
          <div className="progress-track" style={{ height: 12 }}>
            <div className="progress-fill" style={{ width: `${roadmap.overallProgressPercent}%` }} />
          </div>
          <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap', marginTop: '0.85rem' }}>
            <span className="badge badge-neutral">Started: {roadmap.startedModules}/{roadmap.totalModules}</span>
            <span className="badge badge-demonstrated">
              Exercises Passed: {roadmap.completedExercisesCount}/{roadmap.totalExercisesCount}
            </span>
            <span className="badge badge-neutral">
              Projects Submitted: {roadmap.submittedProjectsCount}/{roadmap.totalProjectsCount}
            </span>
            <span className="badge badge-neutral">
              Practice Avg: {Number(roadmap.averagePracticeScorePercent || 0).toFixed(0)}%
            </span>
          </div>
          <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap', marginTop: '0.45rem' }}>
            <span className="badge badge-needs-improvement">High Priority: {roadmap.highPriorityCount}</span>
            <span className="badge badge-untested">Medium Priority: {roadmap.mediumPriorityCount}</span>
            <span className="badge badge-demonstrated">Low Priority: {roadmap.lowPriorityCount}</span>
          </div>
        </div>

        <div className="card">
          <h2 style={{ margin: '0 0 0.5rem', fontSize: '1.1rem' }}>Roadmap Version History</h2>
          {roadmap.history && roadmap.history.length > 0 ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem', maxHeight: 165, overflowY: 'auto' }}>
              {roadmap.history.map((h) => (
                <div
                  key={h.id}
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    padding: '0.4rem 0.6rem',
                    borderRadius: 6,
                    border: '1px solid var(--border-color)',
                    background: h.id === roadmap.id ? 'var(--emerald-100)' : '#ffffff',
                    gap: '0.5rem',
                  }}
                >
                  <div style={{ fontSize: '0.84rem' }}>
                    <strong>v{h.versionNumber}</strong> (Attempt #{h.attemptNumber}) · {h.completedModules}/{h.totalModules} done ({h.progressPercent}%)
                    {h.current && <span className="badge badge-demonstrated" style={{ marginLeft: '0.4rem' }}>Latest</span>}
                  </div>
                  {h.id !== roadmap.id && (
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => handleLoadVersion(h.id)}
                    >
                      View
                    </button>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <p style={{ margin: 0, color: 'var(--text-muted)', fontSize: '0.88rem' }}>No previous versions yet.</p>
          )}
        </div>
      </div>

      {/* Skill-Wise Progress */}
      <div className="card" style={{ marginTop: '1rem' }}>
        <h2 style={{ marginTop: 0 }}>Skill-Wise Readiness &amp; Learning Progress</h2>
        <div className="grid-4" style={{ marginTop: '0.75rem' }}>
          {roadmap.skillProgress.map((sp) => (
            <div
              key={sp.skillId}
              style={{
                border: '1px solid var(--border-color)',
                borderRadius: 8,
                padding: '0.9rem',
                background: '#fafcfb',
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.35rem', flexWrap: 'wrap', marginBottom: '0.4rem' }}>
                <ProficiencyBadge status={sp.proficiencyStatus} />
                <PriorityBadge priority={sp.priority} />
              </div>
              <h3 style={{ margin: '0.3rem 0', fontSize: '1rem' }}>{sp.skillName}</h3>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginBottom: '0.35rem' }}>
                Score: <strong>{Number(sp.scorePercent).toFixed(0)}%</strong> (Target {Number(sp.thresholdPercent).toFixed(0)}%) · Weight {Number(sp.weightPercent).toFixed(0)}%
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)', marginBottom: '0.35rem' }}>
                Tasks: {sp.attemptedTasks}/{sp.totalTasks} attempted
                {sp.skippedTasks > 0 ? ` · ${sp.skippedTasks} skipped` : ''}
              </div>
              <div style={{ fontSize: '0.79rem', color: 'var(--emerald-900)', marginBottom: '0.5rem', fontStyle: 'italic' }}>
                {sp.trendNote}
              </div>
              <div className="progress-track" style={{ height: 8 }}>
                <div className="progress-fill" style={{ width: `${sp.progressPercent}%` }} />
              </div>
              <div style={{ fontSize: '0.76rem', fontWeight: 600, color: 'var(--emerald-800)', marginTop: '0.35rem' }}>
                {sp.completedModules}/{sp.totalModules} module done · {formatDuration(sp.estimatedMinutes)}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Ordered Interactive Learning Modules */}
      <div style={{ marginTop: '1.25rem' }}>
        <h2 style={{ margin: '0 0 0.75rem', color: 'var(--emerald-900)' }}>
          Interactive Learning Modules ({roadmap.modules.length})
        </h2>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          {roadmap.modules.map((mod) => {
            const isExpanded = !!expandedModuleIds[mod.id];
            const currentTab = activeTabs[mod.id] || 'learn';
            const checkedKeys = draftChecklists[mod.id] || [];
            const noteText = draftNotes[mod.id] || '';
            const allChecked = mod.completionCriteria.length > 0
              && mod.completionCriteria.every((c) => checkedKeys.includes(c.key));
            const notesValid = noteText.trim().length >= 10;
            const exercisesPassed = mod.totalExercisesCount === 0
              || mod.completedExercisesCount === mod.totalExercisesCount;
            const projectPassed = !mod.miniProject || mod.miniProject.passed;
            const readyToComplete = mod.prerequisitesSatisfied && exercisesPassed && projectPassed && allChecked && notesValid;

            return (
              <div key={mod.id} className="card" style={{ marginBottom: 0 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '0.75rem' }}>
                  <div style={{ flex: 1, minWidth: 260 }}>
                    <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', alignItems: 'center', marginBottom: '0.35rem' }}>
                      <span className="badge badge-neutral">Step {mod.moduleOrder}</span>
                      <span className="badge badge-neutral">{mod.skillName}</span>
                      <PriorityBadge priority={mod.priority} />
                      <ProficiencyBadge status={mod.proficiencyStatus} />
                      <DifficultyBadge difficulty={mod.difficulty} label={mod.difficultyLabel} />
                      <ModuleStatusBadge status={mod.status} />
                      <span className="badge badge-neutral">
                        Exercises: {mod.completedExercisesCount}/{mod.totalExercisesCount}
                      </span>
                      {mod.timeSpentSeconds > 0 && (
                        <span className="badge badge-neutral">
                          Time: {formatSeconds(mod.timeSpentSeconds)}
                        </span>
                      )}
                    </div>

                    <h3 style={{ margin: '0.25rem 0', fontSize: '1.15rem' }}>{mod.title}</h3>
                    <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>
                      Est. {formatDuration(mod.estimatedMinutes)} · {mod.prerequisitesSummary}
                      {!mod.prerequisitesSatisfied && (
                        <span style={{ color: 'var(--danger-fg)', fontWeight: 600, marginLeft: '0.45rem' }}>
                          (Complete prerequisite module first)
                        </span>
                      )}
                    </div>
                    {mod.adaptationReason && (
                      <div style={{ fontSize: '0.82rem', color: 'var(--emerald-900)', marginTop: '0.3rem', fontStyle: 'italic' }}>
                        <strong>Why scheduled ({mod.adaptationAction || 'BASELINE'}):</strong> {mod.adaptationReason}
                        {mod.previousScorePercent !== null && mod.previousScorePercent !== undefined && (
                          <span>
                            {' '}({Number(mod.previousScorePercent).toFixed(0)}% → {Number(mod.skillScorePercent).toFixed(0)}%)
                          </span>
                        )}
                      </div>
                    )}
                  </div>

                  <button
                    type="button"
                    className={`btn btn-sm ${isExpanded ? 'btn-outline' : 'btn-primary'}`}
                    onClick={() => handleToggleModule(mod)}
                  >
                    {isExpanded ? 'Collapse Module' : 'Open Learning Workspace'}
                  </button>
                </div>

                {isExpanded && (
                  <div style={{ marginTop: '1rem', paddingTop: '1rem', borderTop: '1px solid var(--border-color)' }}>
                    {/* Sub-navigation Tabs */}
                    <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
                      <button
                        type="button"
                        className={`btn btn-sm ${currentTab === 'learn' ? 'btn-primary' : 'btn-outline'}`}
                        onClick={() => setActiveTabs((p) => ({ ...p, [mod.id]: 'learn' }))}
                      >
                        1. Study &amp; Resources ({mod.resources.length})
                      </button>
                      <button
                        type="button"
                        className={`btn btn-sm ${currentTab === 'exercises' ? 'btn-primary' : 'btn-outline'}`}
                        onClick={() => setActiveTabs((p) => ({ ...p, [mod.id]: 'exercises' }))}
                      >
                        2. Interactive Exercises ({mod.completedExercisesCount}/{mod.totalExercisesCount})
                      </button>
                      {mod.miniProject && (
                        <button
                          type="button"
                          className={`btn btn-sm ${currentTab === 'project' ? 'btn-primary' : 'btn-outline'}`}
                          onClick={() => setActiveTabs((p) => ({ ...p, [mod.id]: 'project' }))}
                        >
                          3. Mini-Project ({mod.miniProject.passed ? 'Passed' : mod.miniProject.status})
                        </button>
                      )}
                      <button
                        type="button"
                        className={`btn btn-sm ${currentTab === 'complete' ? 'btn-primary' : 'btn-outline'}`}
                        onClick={() => setActiveTabs((p) => ({ ...p, [mod.id]: 'complete' }))}
                      >
                        {mod.miniProject ? '4.' : '3.'} Completion &amp; Notes
                      </button>
                    </div>

                    {/* TAB 1: LEARN & RESOURCES */}
                    {currentTab === 'learn' && (
                      <div>
                        <div className="grid-2" style={{ marginBottom: '1rem' }}>
                          <div>
                            <h4 style={{ margin: '0 0 0.4rem', color: 'var(--emerald-900)' }}>Learning Objectives</h4>
                            <ul style={{ margin: 0, paddingLeft: '1.25rem', fontSize: '0.9rem' }}>
                              {mod.learningObjectives.map((obj, idx) => (
                                <li key={idx} style={{ marginBottom: '0.25rem' }}>{obj}</li>
                              ))}
                            </ul>
                          </div>
                          <div>
                            <h4 style={{ margin: '0 0 0.4rem', color: 'var(--emerald-900)' }}>Key Topics</h4>
                            <ul style={{ margin: 0, paddingLeft: '1.25rem', fontSize: '0.9rem' }}>
                              {mod.learningTopics.map((topic, idx) => (
                                <li key={idx} style={{ marginBottom: '0.25rem' }}>{topic}</li>
                              ))}
                            </ul>
                          </div>
                        </div>

                        <h4 style={{ margin: '0 0 0.6rem', color: 'var(--emerald-900)' }}>
                          Curated Study Materials &amp; Verified Links
                        </h4>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
                          {mod.resources.map((res) => (
                            <div
                              key={res.id}
                              style={{
                                border: '1px solid var(--border-color)',
                                borderRadius: 8,
                                padding: '0.85rem',
                                background: res.studied ? '#f3faf6' : '#fafcfb',
                              }}
                            >
                              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '0.5rem' }}>
                                <div>
                                  <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap', marginBottom: '0.25rem' }}>
                                    <span className="badge badge-neutral">{formatResourceType(res.resourceType)}</span>
                                    {res.provider && <span className="badge badge-untested">{res.provider}</span>}
                                    {res.url && res.urlVerified && (
                                      <span className="badge badge-demonstrated">Verified URL</span>
                                    )}
                                    <span className="badge badge-neutral">{formatDuration(res.estimatedMinutes)}</span>
                                  </div>
                                  <strong style={{ fontSize: '0.98rem' }}>{res.title}</strong>
                                  <div style={{ fontSize: '0.86rem', color: 'var(--text-muted)', marginTop: '0.15rem' }}>
                                    {res.description}
                                  </div>
                                </div>

                                <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                                  {res.url && (
                                    <a
                                      href={res.url}
                                      target="_blank"
                                      rel="noreferrer"
                                      className="btn btn-outline btn-sm"
                                    >
                                      Open Source
                                    </a>
                                  )}
                                  <button
                                    type="button"
                                    className={`btn btn-sm ${res.studied ? 'btn-secondary' : 'btn-outline'}`}
                                    onClick={() => handleMarkResourceStudied(mod, res)}
                                    disabled={busyAction === `res-${res.id}`}
                                  >
                                    {res.studied ? 'Studied ✓' : 'Mark Studied'}
                                  </button>
                                </div>
                              </div>

                              {res.contentBody && (
                                res.resourceType === 'CODE_EXAMPLE' ? (
                                  <pre className="code-block" style={{ marginTop: '0.65rem', marginBottom: 0 }}>
                                    {res.contentBody}
                                  </pre>
                                ) : (
                                  <div
                                    style={{
                                      marginTop: '0.65rem',
                                      padding: '0.65rem 0.85rem',
                                      background: '#ffffff',
                                      border: '1px solid var(--border-color)',
                                      borderRadius: 6,
                                      fontSize: '0.88rem',
                                      whiteSpace: 'pre-line',
                                    }}
                                  >
                                    {res.contentBody}
                                  </div>
                                )
                              )}
                            </div>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* TAB 2: INTERACTIVE EXERCISES */}
                    {currentTab === 'exercises' && (
                      <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                        {mod.interactiveExercises.map((ex) => {
                          const val = exerciseAnswers[ex.id] ?? '';
                          const hintVisible = !!openHints[`ex-${ex.id}`];

                          return (
                            <div
                              key={ex.id}
                              style={{
                                border: '1px solid var(--border-color)',
                                borderRadius: 8,
                                padding: '0.95rem',
                                background: '#ffffff',
                              }}
                            >
                              <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.45rem', marginBottom: '0.4rem' }}>
                                <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', alignItems: 'center' }}>
                                  <QuestionTypeBadge type={ex.questionType} />
                                  <DifficultyBadge difficulty={ex.difficulty} label={ex.difficultyLabel} />
                                  {ex.attempted && (
                                    <span className={`badge ${ex.passed ? 'badge-demonstrated' : 'badge-needs-improvement'}`}>
                                      {ex.passed ? 'Passed' : 'Needs Retry'} ({Number(ex.earnedScore)}/{Number(ex.maxScore)})
                                    </span>
                                  )}
                                </div>
                                <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                                  Attempts: {ex.attemptCount} · Max {Number(ex.maxScore)} pts
                                </span>
                              </div>

                              <h4 style={{ margin: '0.2rem 0 0.35rem' }}>
                                Exercise {ex.exerciseOrder}: {ex.title}
                              </h4>
                              <p style={{ margin: '0 0 0.55rem', fontSize: '0.92rem' }}>{ex.prompt}</p>

                              {ex.instructions && (
                                <div className="alert alert-info" style={{ fontSize: '0.84rem', marginBottom: '0.55rem' }}>
                                  <strong>Instructions:</strong> {ex.instructions}
                                </div>
                              )}

                              {ex.hints && (
                                <div style={{ marginBottom: '0.6rem' }}>
                                  <button
                                    type="button"
                                    className="btn btn-outline btn-sm"
                                    onClick={() => setOpenHints((p) => ({ ...p, [`ex-${ex.id}`]: !hintVisible }))}
                                  >
                                    {hintVisible ? 'Hide Hint' : 'Show Hint'}
                                  </button>
                                  {hintVisible && (
                                    <div className="alert alert-info" style={{ fontSize: '0.84rem', marginTop: '0.45rem', marginBottom: 0 }}>
                                      <strong>Hint:</strong> {ex.hints}
                                    </div>
                                  )}
                                </div>
                              )}

                              {ex.questionType === 'SQL_TASK' && schemaInfo?.tables && (
                                <div className="alert alert-info" style={{ fontSize: '0.82rem', marginBottom: '0.55rem' }}>
                                  <strong>SQL Sandbox Tables (Read-only SELECT):</strong>{' '}
                                  {schemaInfo.tables.map((t) => `${t.name}(${t.columns.join(', ')})`).join(' · ')}
                                </div>
                              )}

                              {ex.questionType === 'CONCEPT_CHECK' ? (
                                <div style={{ marginBottom: '0.7rem' }}>
                                  {(ex.options || []).map((opt) => (
                                    <label
                                      key={opt.key}
                                      className={`option-card ${val === opt.key ? 'selected' : ''}`}
                                    >
                                      <input
                                        type="radio"
                                        name={`ex-${ex.id}`}
                                        value={opt.key}
                                        checked={val === opt.key}
                                        onChange={() => setExerciseAnswers((p) => ({ ...p, [ex.id]: opt.key }))}
                                      />
                                      <span><strong>{opt.key}.</strong> {opt.text}</span>
                                    </label>
                                  ))}
                                </div>
                              ) : (
                                <textarea
                                  className="code-editor"
                                  style={{ minHeight: 165, marginBottom: '0.65rem' }}
                                  value={val}
                                  onChange={(e) => setExerciseAnswers((p) => ({ ...p, [ex.id]: e.target.value }))}
                                  spellCheck={false}
                                />
                              )}

                              <button
                                type="button"
                                className="btn btn-primary btn-sm"
                                onClick={() => handleSubmitExercise(mod, ex)}
                                disabled={busyAction === `ex-${ex.id}`}
                              >
                                {busyAction === `ex-${ex.id}` ? 'Evaluating...' : 'Submit Exercise'}
                              </button>

                              {ex.evaluationFeedback && (
                                <div
                                  className={`alert ${ex.passed ? 'alert-success' : 'alert-info'}`}
                                  style={{ marginTop: '0.65rem', marginBottom: 0 }}
                                >
                                  <strong>Score: {Number(ex.earnedScore)}/{Number(ex.maxScore)} — </strong>
                                  {ex.evaluationFeedback}
                                </div>
                              )}
                            </div>
                          );
                        })}
                      </div>
                    )}

                    {/* TAB 3: MINI-PROJECT */}
                    {currentTab === 'project' && mod.miniProject && (
                      <div style={{ border: '1px solid var(--border-color)', borderRadius: 8, padding: '1rem', background: '#ffffff' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.5rem' }}>
                          <h4 style={{ margin: 0, fontSize: '1.08rem', color: 'var(--emerald-900)' }}>
                            {mod.miniProject.title}
                          </h4>
                          <span className={`badge ${mod.miniProject.passed ? 'badge-demonstrated' : 'badge-neutral'}`}>
                            {mod.miniProject.status} · {Number(mod.miniProject.earnedScore)}/{Number(mod.miniProject.maxScore)} pts
                          </span>
                        </div>

                        <p style={{ margin: '0 0 0.75rem', fontSize: '0.92rem' }}>
                          {mod.miniProject.problemStatement}
                        </p>

                        <div className="grid-2" style={{ marginBottom: '0.75rem' }}>
                          <div>
                            <strong style={{ fontSize: '0.88rem', color: 'var(--emerald-900)' }}>Requirements</strong>
                            <ul style={{ margin: '0.35rem 0 0', paddingLeft: '1.2rem', fontSize: '0.86rem' }}>
                              {mod.miniProject.requirements.map((r, i) => <li key={i}>{r}</li>)}
                            </ul>
                          </div>
                          <div>
                            <strong style={{ fontSize: '0.88rem', color: 'var(--emerald-900)' }}>Expected Deliverables &amp; Criteria</strong>
                            <ul style={{ margin: '0.35rem 0 0', paddingLeft: '1.2rem', fontSize: '0.86rem' }}>
                              {mod.miniProject.expectedDeliverables.map((d, i) => <li key={`d-${i}`}>{d}</li>)}
                              {mod.miniProject.evaluationCriteriaLabels.map((c, i) => <li key={`c-${i}`}>Criterion: {c}</li>)}
                            </ul>
                          </div>
                        </div>

                        {mod.miniProject.hints && (
                          <div style={{ marginBottom: '0.75rem' }}>
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => setOpenHints((p) => ({
                                ...p,
                                [`proj-${mod.miniProject.id}`]: !p[`proj-${mod.miniProject.id}`],
                              }))}
                            >
                              {openHints[`proj-${mod.miniProject.id}`] ? 'Hide Project Hints' : 'Show Project Hints'}
                            </button>
                            {openHints[`proj-${mod.miniProject.id}`] && (
                              <div className="alert alert-info" style={{ fontSize: '0.84rem', marginTop: '0.45rem', marginBottom: 0 }}>
                                <strong>Hint:</strong> {mod.miniProject.hints}
                              </div>
                            )}
                          </div>
                        )}

                        <div className="form-group">
                          <label style={{ display: 'block', fontWeight: 600, fontSize: '0.86rem', marginBottom: '0.3rem' }}>
                            Your Mini-Project Solution &amp; Implementation Summary
                          </label>
                          <textarea
                            className="code-editor"
                            style={{ minHeight: 170 }}
                            placeholder="Paste your code/SQL/architecture implementation and explain how it satisfies each requirement..."
                            value={projectDrafts[mod.miniProject.id]?.submissionText || ''}
                            onChange={(e) => setProjectDrafts((p) => ({
                              ...p,
                              [mod.miniProject.id]: {
                                ...(p[mod.miniProject.id] || {}),
                                submissionText: e.target.value,
                              },
                            }))}
                            spellCheck={false}
                          />
                        </div>

                        <div className="form-group">
                          <label style={{ display: 'block', fontWeight: 600, fontSize: '0.86rem', marginBottom: '0.3rem' }}>
                            Optional Repository / Gist URL
                          </label>
                          <input
                            type="url"
                            className="input"
                            placeholder="https://github.com/..."
                            value={projectDrafts[mod.miniProject.id]?.artifactUrl || ''}
                            onChange={(e) => setProjectDrafts((p) => ({
                              ...p,
                              [mod.miniProject.id]: {
                                ...(p[mod.miniProject.id] || {}),
                                artifactUrl: e.target.value,
                              },
                            }))}
                          />
                        </div>

                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          onClick={() => handleSubmitMiniProject(mod, mod.miniProject)}
                          disabled={busyAction === `proj-${mod.miniProject.id}`}
                        >
                          {busyAction === `proj-${mod.miniProject.id}` ? 'Evaluating Mini-Project...' : 'Submit Mini-Project'}
                        </button>

                        {mod.miniProject.evaluationFeedback && (
                          <div
                            className={`alert ${mod.miniProject.passed ? 'alert-success' : 'alert-info'}`}
                            style={{ marginTop: '0.75rem', marginBottom: 0 }}
                          >
                            <strong>Project Score: {Number(mod.miniProject.earnedScore)}/{Number(mod.miniProject.maxScore)} — </strong>
                            {mod.miniProject.evaluationFeedback}
                          </div>
                        )}
                      </div>
                    )}

                    {/* TAB 4: COMPLETION & VERIFICATION */}
                    {currentTab === 'complete' && (
                      <div style={{ background: '#f6faf8', border: '1px solid var(--border-color)', borderRadius: 8, padding: '0.95rem' }}>
                        <h4 style={{ margin: '0 0 0.5rem', color: 'var(--emerald-900)' }}>
                          Completion Requirements &amp; Verification
                        </h4>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem', marginBottom: '0.75rem' }}>
                          {mod.completionCriteria.map((criterion) => {
                            const checked = checkedKeys.includes(criterion.key);
                            return (
                              <label
                                key={criterion.key}
                                style={{ display: 'flex', alignItems: 'center', gap: '0.55rem', fontSize: '0.9rem', cursor: 'pointer' }}
                              >
                                <input
                                  type="checkbox"
                                  checked={checked}
                                  onChange={() => handleToggleCriterion(mod.id, criterion.key)}
                                />
                                <span>{criterion.label}</span>
                              </label>
                            );
                          })}
                        </div>

                        <div className="form-group" style={{ marginBottom: '0.75rem' }}>
                          <label style={{ display: 'block', fontWeight: 600, fontSize: '0.86rem', marginBottom: '0.3rem' }}>
                            Practical Deliverable &amp; Reflection Notes (required, min 10 characters)
                          </label>
                          <textarea
                            className="textarea"
                            rows={3}
                            placeholder="Summarize what you practiced, verified, and learned..."
                            value={noteText}
                            onChange={(e) => setDraftNotes((prev) => ({ ...prev, [mod.id]: e.target.value }))}
                          />
                        </div>

                        <div style={{ display: 'flex', gap: '0.55rem', alignItems: 'center', flexWrap: 'wrap' }}>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            onClick={() => handleSaveProgress(mod)}
                            disabled={busyAction === `save-${mod.id}`}
                          >
                            {busyAction === `save-${mod.id}` ? 'Saving...' : 'Save Checklist Progress'}
                          </button>

                          {mod.status !== 'COMPLETED' ? (
                            <button
                              type="button"
                              className="btn btn-primary btn-sm"
                              onClick={() => handleCompleteModule(mod)}
                              disabled={busyAction === `complete-${mod.id}` || !readyToComplete}
                            >
                              {busyAction === `complete-${mod.id}` ? 'Validating...' : 'Mark Module Completed'}
                            </button>
                          ) : (
                            <span className="badge badge-demonstrated">Verified Completed</span>
                          )}

                          {mod.status !== 'COMPLETED' && !readyToComplete && (
                            <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                              {!mod.prerequisitesSatisfied
                                ? 'Locked until prerequisite module is completed.'
                                : !exercisesPassed
                                  ? 'Pass all interactive exercises (>= 60%) first.'
                                  : !projectPassed
                                    ? 'Submit and pass the mini-project first.'
                                    : 'Check all criteria and enter verification notes to unlock.'}
                            </span>
                          )}
                        </div>
                      </div>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
