import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';

const ROLE_CATEGORIES = [
  'Backend',
  'Frontend',
  'Full Stack',
  'Data & AI',
  'Cloud & DevOps',
  'Security',
  'Custom',
];

const TARGET_LEVELS = [
  'Intern / Entry-Level',
  'Junior (0-2 Years)',
  'Mid-Level',
];

const SKILL_CATEGORIES = ['TECHNICAL', 'FOUNDATIONAL', 'SUPPORTING'];
const SKILL_IMPORTANCES = ['HIGH', 'MEDIUM', 'LOW'];

function normalizeText(value) {
  return (value || '').trim().replace(/\s+/g, ' ').toLowerCase();
}

function categoryBadgeClass(category) {
  if (category === 'TECHNICAL') return 'badge-demonstrated';
  if (category === 'FOUNDATIONAL') return 'badge-needs-improvement';
  return 'badge-neutral';
}

export default function DashboardRolesPage() {
  const [roles, setRoles] = useState([]);
  const [popularRoles, setPopularRoles] = useState([]);
  const [goals, setGoals] = useState([]);
  const [skillCatalog, setSkillCatalog] = useState([]);
  const [selectedRoleId, setSelectedRoleId] = useState(null);
  const [skillMap, setSkillMap] = useState(null);
  const [skillMapLoading, setSkillMapLoading] = useState(false);
  const [assessmentStatus, setAssessmentStatus] = useState(null);
  const [assessmentDifficulty, setAssessmentDifficulty] = useState('INTERMEDIATE');
  const [tasksPerSkill, setTasksPerSkill] = useState(3);
  const [generatingAssessmentForRoleId, setGeneratingAssessmentForRoleId] = useState(null);

  const [searchTerm, setSearchTerm] = useState('');
  const [searchResults, setSearchResults] = useState(null);
  const [searching, setSearching] = useState(false);

  const [loading, setLoading] = useState(true);
  const [startingRoleId, setStartingRoleId] = useState(null);
  const [selectingGoalRoleId, setSelectingGoalRoleId] = useState(null);
  const [archivingGoalId, setArchivingGoalId] = useState(null);
  const [error, setError] = useState('');
  const [statusMessage, setStatusMessage] = useState('');

  // Custom role & AI Skill Map Review modal state
  const [showConfirmModal, setShowConfirmModal] = useState(false);
  const [customTitle, setCustomTitle] = useState('');
  const [customCategory, setCustomCategory] = useState('Custom');
  const [customTargetLevel, setCustomTargetLevel] = useState('Intern / Entry-Level');
  const [customDescription, setCustomDescription] = useState('');
  const [selectedSkillIds, setSelectedSkillIds] = useState([]);

  const [analyzing, setAnalyzing] = useState(false);
  const [analyzedSkills, setAnalyzedSkills] = useState([]);
  const [analysisMeta, setAnalysisMeta] = useState(null);
  const [creatingCustom, setCreatingCustom] = useState(false);
  const [modalError, setModalError] = useState('');

  const navigate = useNavigate();

  useEffect(() => {
    let active = true;
    async function loadDashboard() {
      try {
        const [allRoles, userGoals, catalog] = await Promise.all([
          api.listRoles(),
          api.listUserGoals(),
          api.listSkillCatalog(),
        ]);
        if (!active) return;
        setRoles(allRoles);
        setPopularRoles(allRoles.filter((r) => r.popular));
        setGoals(userGoals);
        setSkillCatalog(catalog);
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    }
    loadDashboard();
    return () => { active = false; };
  }, []);

  useEffect(() => {
    const trimmed = searchTerm.trim();
    if (!trimmed) {
      setSearchResults(null);
      setSearching(false);
      return;
    }

    let active = true;
    setSearching(true);
    const timer = window.setTimeout(() => {
      api.searchRoles(trimmed)
        .then((data) => {
          if (active) setSearchResults(data);
        })
        .catch((err) => {
          if (active) setError(err.message);
        })
        .finally(() => {
          if (active) setSearching(false);
        });
    }, 200);

    return () => {
      active = false;
      window.clearTimeout(timer);
    };
  }, [searchTerm]);

  useEffect(() => {
    if (!selectedRoleId) {
      setSkillMap(null);
      setAssessmentStatus(null);
      return;
    }
    let active = true;
    setSkillMapLoading(true);
    Promise.all([
      api.getRoleSkillMap(selectedRoleId),
      api.getAssessmentStatus(selectedRoleId).catch(() => null),
    ])
      .then(([mapData, statusData]) => {
        if (!active) return;
        setSkillMap(mapData);
        setAssessmentStatus(statusData);
      })
      .catch((err) => { if (active) setError(err.message); })
      .finally(() => { if (active) setSkillMapLoading(false); });
    return () => { active = false; };
  }, [selectedRoleId]);

  const exactMatchRole = useMemo(() => {
    const norm = normalizeText(searchTerm);
    if (!norm) return null;
    return roles.find((r) => normalizeText(r.title) === norm) || null;
  }, [roles, searchTerm]);

  const goalsByRoleId = useMemo(() => {
    const map = new Map();
    goals.forEach((g) => map.set(g.roleId, g));
    return map;
  }, [goals]);

  const totalAnalyzedWeight = useMemo(() => {
    return analyzedSkills.reduce((sum, item) => sum + (Number(item.weight) || 0), 0);
  }, [analyzedSkills]);

  const refreshRolesAndGoals = async (preferredRoleId) => {
    const [allRoles, userGoals] = await Promise.all([
      api.listRoles(),
      api.listUserGoals(),
    ]);
    setRoles(allRoles);
    setGoals(userGoals);
    if (preferredRoleId) {
      setSelectedRoleId(preferredRoleId);
      const [updatedMap, updatedStatus] = await Promise.all([
        api.getRoleSkillMap(preferredRoleId),
        api.getAssessmentStatus(preferredRoleId).catch(() => null),
      ]);
      setSkillMap(updatedMap);
      setAssessmentStatus(updatedStatus);
    }
  };

  const handleSelectGoal = async (role, e) => {
    if (e) e.stopPropagation();
    setError('');
    setStatusMessage('');
    setSelectingGoalRoleId(role.id);
    try {
      await api.selectCareerGoal({ roleId: role.id, setAsPrimary: true });
      await refreshRolesAndGoals(role.id);
      setStatusMessage(`"${role.title}" is now set as your active career goal.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setSelectingGoalRoleId(null);
    }
  };

  const handleArchiveGoal = async (goalId) => {
    setError('');
    setStatusMessage('');
    setArchivingGoalId(goalId);
    try {
      const archived = await api.archiveUserGoal(goalId);
      const userGoals = await api.listUserGoals();
      setGoals(userGoals);
      setStatusMessage(`Archived goal "${archived.roleTitle}". Your past assessment history is preserved.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setArchivingGoalId(null);
    }
  };

  const handleGenerateAssessment = async (roleId, regenerateMissingOnly = true, e) => {
    if (e) e.stopPropagation();
    if (!roleId) return;
    setGeneratingAssessmentForRoleId(roleId);
    setError('');
    setStatusMessage('');
    try {
      const res = await api.generateRoleAssessment(roleId, {
        difficulty: assessmentDifficulty,
        tasksPerSkill: Number(tasksPerSkill),
        regenerateMissingOnly,
      });
      await refreshRolesAndGoals(roleId);
      setAssessmentStatus(res);
      setStatusMessage(res.statusMessage);
    } catch (err) {
      setError(err.message);
    } finally {
      setGeneratingAssessmentForRoleId(null);
    }
  };

  const handleStartAssessment = async (roleId, e) => {
    if (e) e.stopPropagation();
    if (!roleId) return;
    setStartingRoleId(roleId);
    setError('');
    setStatusMessage('');
    try {
      const currentStatus = await api.getAssessmentStatus(roleId).catch(() => null);
      if (currentStatus && !currentStatus.ready) {
        setStatusMessage(`Preparing ${currentStatus.missingQuestions} missing assessment task(s) for this role...`);
        const generated = await api.generateRoleAssessment(roleId, {
          difficulty: assessmentDifficulty,
          tasksPerSkill: Number(tasksPerSkill),
          regenerateMissingOnly: true,
        });
        setAssessmentStatus(generated);
      }
      await api.selectCareerGoal({ roleId, setAsPrimary: true }).catch(() => {});
      const attempt = await api.startAttempt(roleId);
      navigate(`/attempts/${attempt.attemptId}`);
    } catch (err) {
      setError(err.message);
      setStartingRoleId(null);
    }
  };

  const runRoleAnalysis = async (roleTitleToAnalyze, targetLevelToUse, forceRefresh = false) => {
    const cleaned = (roleTitleToAnalyze || '').trim().replace(/\s+/g, ' ');
    if (cleaned.length < 2) {
      setModalError('Enter a career role name (at least 2 characters) to analyze.');
      return;
    }

    setModalError('');
    setAnalyzing(true);
    try {
      const res = await api.analyzeRole({
        roleName: cleaned,
        targetLevel: targetLevelToUse,
        forceRefresh,
      });
      setCustomTitle(res.roleName);
      setCustomCategory(res.category || 'Custom');
      setCustomDescription(res.description || '');
      setAnalyzedSkills(res.skills || []);
      setAnalysisMeta({
        analysisSource: res.analysisSource,
        fromCache: res.fromCache,
        alreadyPersisted: res.alreadyPersisted,
        existingRoleId: res.existingRoleId,
        notice: res.notice,
      });
    } catch (err) {
      setModalError(err.message);
    } finally {
      setAnalyzing(false);
    }
  };

  const openRoleModal = async (initialTitle = '', autoAnalyze = false) => {
    const cleaned = (initialTitle || searchTerm).trim().replace(/\s+/g, ' ');
    setModalError('');
    setCustomTitle(cleaned);
    setCustomCategory('Custom');
    setCustomTargetLevel('Intern / Entry-Level');
    setCustomDescription('');
    setSelectedSkillIds([]);
    setAnalyzedSkills([]);
    setAnalysisMeta(null);
    setShowConfirmModal(true);

    if (autoAnalyze && cleaned.length >= 2) {
      await runRoleAnalysis(cleaned, 'Intern / Entry-Level', false);
    }
  };

  const toggleSkillSelection = (skillId) => {
    setSelectedSkillIds((prev) =>
      prev.includes(skillId) ? prev.filter((id) => id !== skillId) : [...prev, skillId]
    );
  };

  const updateAnalyzedSkill = (index, field, value) => {
    setAnalyzedSkills((prev) =>
      prev.map((item, idx) => (idx === index ? { ...item, [field]: value } : item))
    );
  };

  const removeAnalyzedSkill = (index) => {
    if (analyzedSkills.length <= 1) return;
    setAnalyzedSkills((prev) => prev.filter((_, idx) => idx !== index));
  };

  const addCustomSkillRow = () => {
    if (analyzedSkills.length >= 12) return;
    setAnalyzedSkills((prev) => [
      ...prev,
      {
        name: '',
        category: 'TECHNICAL',
        description: '',
        weight: 10,
        importance: 'MEDIUM',
        whyItMatters: '',
      },
    ]);
  };

  const normalizeReviewedWeights = () => {
    if (analyzedSkills.length === 0) return;
    const total = analyzedSkills.reduce((sum, s) => sum + Math.max(0.01, Number(s.weight) || 0), 0);
    if (total <= 0) return;

    let running = 0;
    let maxIdx = 0;
    const scaled = analyzedSkills.map((s, idx) => {
      const w = Math.max(1, Math.round(((Math.max(0.01, Number(s.weight) || 0) / total) * 100) * 100) / 100);
      running += w;
      if (w > (Number(analyzedSkills[maxIdx].weight) || 0)) {
        maxIdx = idx;
      }
      return { ...s, weight: w };
    });

    const diff = Math.round((100 - running) * 100) / 100;
    if (diff !== 0) {
      scaled[maxIdx] = {
        ...scaled[maxIdx],
        weight: Math.round((scaled[maxIdx].weight + diff) * 100) / 100,
      };
    }
    setAnalyzedSkills(scaled);
  };

  const handleConfirmSaveRole = async (e) => {
    e.preventDefault();
    const cleanedTitle = customTitle.trim().replace(/\s+/g, ' ');
    if (cleanedTitle.length < 2) {
      setModalError('Please enter a career role name (at least 2 characters).');
      return;
    }

    if (analyzedSkills.length > 0) {
      const invalidSkill = analyzedSkills.find(
        (s) => !s.name?.trim() || !s.description?.trim() || Number(s.weight) <= 0
      );
      if (invalidSkill) {
        setModalError('Each skill in the reviewed skill map requires a name, description, and positive weight.');
        return;
      }
    }

    setModalError('');
    setCreatingCustom(true);
    try {
      const payload = {
        title: cleanedTitle,
        description: customDescription.trim(),
        category: customCategory,
        targetLevel: customTargetLevel,
        skillIds: analyzedSkills.length === 0 && selectedSkillIds.length > 0 ? selectedSkillIds : null,
        analyzedSkills: analyzedSkills.length > 0
          ? analyzedSkills.map((s) => ({
              name: s.name.trim(),
              category: s.category,
              description: s.description.trim(),
              weight: Number(s.weight),
              importance: s.importance,
              whyItMatters: s.whyItMatters?.trim() || '',
            }))
          : null,
        analysisSource: analysisMeta?.analysisSource || null,
        selectAsGoal: true,
      };

      let savedRoleId;
      if (analysisMeta?.existingRoleId && analyzedSkills.length > 0) {
        const applied = await api.applyRoleAnalysis(analysisMeta.existingRoleId, payload);
        savedRoleId = applied.role.id;
        setStatusMessage(`Saved reviewed skill map for "${applied.role.title}" in PostgreSQL.`);
      } else {
        const created = await api.createCustomRole(payload);
        savedRoleId = created.id;
        setStatusMessage(`Saved "${created.title}" with your reviewed skill map and added it to your goals.`);
      }

      setShowConfirmModal(false);
      setSearchTerm('');
      setSearchResults(null);
      await refreshRolesAndGoals(savedRoleId);
    } catch (err) {
      setModalError(err.message);
    } finally {
      setCreatingCustom(false);
    }
  };

  if (loading) {
    return <div className="card">Loading career roles, goals, and skill maps...</div>;
  }

  return (
    <div>
      <div className="card" style={{ background: 'var(--emerald-900)', color: '#ffffff' }}>
        <h1 style={{ margin: '0 0 0.4rem', fontSize: '1.6rem' }}>
          Choose or Analyze Your Career Goal
        </h1>
        <p style={{ margin: 0, opacity: 0.9, maxWidth: 780 }}>
          Pick a predefined role or enter any career role to have AI identify required technical,
          foundational, and supporting skills with weights and explanations you can review before saving.
        </p>
      </div>

      {/* Career Goal Search & AI Analysis Entry */}
      <div className="card" style={{ marginTop: '1rem' }}>
        <label htmlFor="career-role-search" style={{ display: 'block', fontWeight: 700, color: 'var(--emerald-900)', marginBottom: '0.45rem' }}>
          Search Predefined Roles or Analyze Any Career Role with AI
        </label>
        <div className="role-search-row">
          <input
            id="career-role-search"
            className="input"
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="e.g., Machine Learning Engineer, Site Reliability Engineer, Python Developer..."
          />
          {searchTerm && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => { setSearchTerm(''); setSearchResults(null); }}
            >
              Clear
            </button>
          )}
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => openRoleModal(searchTerm, true)}
            disabled={searchTerm.trim().length < 2}
          >
            Analyze Role with AI
          </button>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => openRoleModal(searchTerm, searchTerm.trim().length >= 2)}
          >
            + Custom Role
          </button>
        </div>

        {searchTerm.trim().length >= 2 && !searching && !exactMatchRole && (
          <div className="alert alert-info" style={{ marginTop: '0.8rem', marginBottom: 0, display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.6rem' }}>
            <span>
              Analyze <strong>{searchTerm.trim().replace(/\s+/g, ' ')}</strong> to generate its weighted skill map and review it before saving.
            </span>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => openRoleModal(searchTerm, true)}
            >
              Analyze &amp; Review &ldquo;{searchTerm.trim().replace(/\s+/g, ' ')}&rdquo;
            </button>
          </div>
        )}

        {popularRoles.length > 0 && (
          <div style={{ marginTop: '0.95rem' }}>
            <div style={{ fontSize: '0.8rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.04em', color: 'var(--text-muted)', marginBottom: '0.45rem' }}>
              Popular Career Roles
            </div>
            <div className="role-chip-list">
              {popularRoles.map((role) => {
                const isSelected = selectedRoleId === role.id;
                return (
                  <button
                    key={role.id}
                    type="button"
                    className={`role-chip ${isSelected ? 'active' : ''}`}
                    onClick={() => {
                      setSearchTerm('');
                      setSearchResults(null);
                      setSelectedRoleId(role.id);
                    }}
                  >
                    {role.title}
                  </button>
                );
              })}
            </div>
          </div>
        )}
      </div>

      {error && <div className="alert alert-error" style={{ marginTop: '1rem' }}>{error}</div>}
      {statusMessage && <div className="alert alert-success" style={{ marginTop: '1rem' }}>{statusMessage}</div>}

      {/* User's Selected Career Goals */}
      {goals.length > 0 && (
        <div className="card" style={{ marginTop: '1rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.75rem' }}>
            <div>
              <h2 style={{ margin: 0, fontSize: '1.15rem', color: 'var(--emerald-900)' }}>
                Your Selected Career Goals ({goals.length})
              </h2>
              <p style={{ margin: '0.15rem 0 0', fontSize: '0.86rem', color: 'var(--text-muted)' }}>
                Switch between goals anytime—your previous attempts and scores stay saved.
              </p>
            </div>
          </div>

          <div className="goal-strip">
            {goals.map((g) => (
              <div
                key={g.goalId}
                className={`goal-item ${g.primary ? 'goal-item--primary' : ''}`}
                onClick={() => setSelectedRoleId(g.roleId)}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.4rem', flexWrap: 'wrap' }}>
                  <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
                    {g.primary && <span className="badge badge-demonstrated">Primary Goal</span>}
                    <span className="badge badge-neutral">
                      {g.sourceType === 'CUSTOM' ? 'Custom' : g.category}
                    </span>
                  </div>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                    {g.attemptCount} {g.attemptCount === 1 ? 'attempt' : 'attempts'}
                  </span>
                </div>

                <div style={{ fontWeight: 700, fontSize: '1rem', marginTop: '0.4rem', color: 'var(--emerald-900)' }}>
                  {g.roleTitle}
                </div>

                <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginTop: '0.2rem' }}>
                  {g.latestOverallScore !== null
                    ? `Latest: ${Number(g.latestOverallScore).toFixed(1)}% · ${g.latestReadinessLabel}`
                    : `${g.availableAssessmentQuestions} assessment tasks available`}
                </div>

                <div style={{ display: 'flex', gap: '0.45rem', marginTop: '0.65rem', flexWrap: 'wrap' }} onClick={(e) => e.stopPropagation()}>
                  {!g.primary && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => handleSelectGoal({ id: g.roleId, title: g.roleTitle })}
                      disabled={selectingGoalRoleId === g.roleId}
                    >
                      Set Primary
                    </button>
                  )}
                  {g.availableAssessmentQuestions > 0 ? (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={(e) => handleStartAssessment(g.roleId, e)}
                      disabled={startingRoleId === g.roleId}
                    >
                      {startingRoleId === g.roleId ? 'Starting...' : 'Assess'}
                    </button>
                  ) : (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={(e) => handleGenerateAssessment(g.roleId, true, e)}
                      disabled={generatingAssessmentForRoleId === g.roleId}
                    >
                      {generatingAssessmentForRoleId === g.roleId ? 'Generating...' : 'Generate Tasks'}
                    </button>
                  )}
                  {g.attemptCount > 0 && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => navigate(`/roadmap?roleId=${g.roleId}`)}
                    >
                      Roadmap
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    onClick={() => handleArchiveGoal(g.goalId)}
                    disabled={archivingGoalId === g.goalId}
                  >
                    {archivingGoalId === g.goalId ? 'Removing...' : 'Archive'}
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Search Results (shown only while searching) */}
      {(searching || searchResults !== null) && (
        <div style={{ marginTop: '1.25rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem', flexWrap: 'wrap', gap: '0.5rem' }}>
            <h2 style={{ margin: 0, fontSize: '1.15rem', color: 'var(--emerald-900)' }}>
              {searching ? 'Searching roles...' : `Matching Roles (${(searchResults || []).length})`}
            </h2>
          </div>

          {!searching && (searchResults || []).length === 0 ? (
            <div className="card">
              <p style={{ margin: '0 0 0.75rem', color: 'var(--text-muted)' }}>
                No existing career roles matched <strong>&ldquo;{searchTerm}&rdquo;</strong>.
              </p>
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => openRoleModal(searchTerm, true)}
              >
                Analyze &amp; Create &ldquo;{searchTerm.trim()}&rdquo; with AI
              </button>
            </div>
          ) : (
            <div className="role-chip-list">
              {(searchResults || []).map((role) => {
                const isSelected = selectedRoleId === role.id;
                return (
                  <button
                    key={role.id}
                    type="button"
                    className={`role-chip ${isSelected ? 'active' : ''}`}
                    onClick={() => setSelectedRoleId(role.id)}
                  >
                    {role.title} · {role.category}
                  </button>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* Selected Career Role & Skill Map Box (appears only when a career option is selected) */}
      {selectedRoleId && skillMap && (
        <div className="card" style={{ marginTop: '1.25rem', borderColor: 'var(--emerald-900)', borderWidth: 2 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '0.75rem' }}>
            <div style={{ flex: '1 1 360px' }}>
              <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap', marginBottom: '0.45rem' }}>
                <span className={`badge ${skillMap.role.sourceType === 'CUSTOM' ? 'badge-needs-improvement' : 'badge-demonstrated'}`}>
                  {skillMap.role.sourceType === 'CUSTOM' ? 'Custom Role' : 'Predefined Role'}
                </span>
                <span className="badge badge-neutral">{skillMap.role.category}</span>
                {goalsByRoleId.get(skillMap.role.id) && (
                  <span className="badge badge-demonstrated">
                    {goalsByRoleId.get(skillMap.role.id).primary ? 'Primary Goal' : 'Active Goal'}
                  </span>
                )}
              </div>
              <h2 style={{ margin: 0, color: 'var(--emerald-900)' }}>
                {skillMap.role.title}
                {skillMapLoading && <span style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginLeft: '0.5rem' }}>(Updating...)</span>}
              </h2>
              <p style={{ margin: '0.3rem 0 0', color: 'var(--text-muted)', fontSize: '0.92rem' }}>
                {skillMap.role.description}
              </p>
              <p style={{ margin: '0.35rem 0 0', color: 'var(--text-muted)', fontSize: '0.86rem' }}>
                Each skill requires at least <strong>75%</strong> score across minimum required tasks to earn <strong>Demonstrated</strong> status.
              </p>
              {assessmentStatus && (
                <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center', flexWrap: 'wrap', marginTop: '0.55rem' }}>
                  <span className={`badge ${assessmentStatus.ready ? 'badge-demonstrated' : 'badge-needs-improvement'}`}>
                    {assessmentStatus.ready
                      ? `Assessment Ready (${assessmentStatus.totalQuestions} tasks)`
                      : `Incomplete (${assessmentStatus.missingQuestions} more task(s) needed)`}
                  </span>
                  <span className="badge badge-neutral">
                    Source: {assessmentStatus.generationSource} ({assessmentStatus.aiModel})
                  </span>
                </div>
              )}
            </div>

            <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
              <button
                type="button"
                className={`btn btn-sm ${goalsByRoleId.get(skillMap.role.id)?.primary ? 'btn-secondary' : 'btn-outline'}`}
                onClick={() => handleSelectGoal(skillMap.role)}
                disabled={selectingGoalRoleId === skillMap.role.id}
              >
                {selectingGoalRoleId === skillMap.role.id
                  ? 'Saving Goal...'
                  : goalsByRoleId.get(skillMap.role.id)?.primary
                    ? 'Primary Goal'
                    : 'Select Career Goal'}
              </button>
              {skillMap.role.code !== 'JAVA_INTERN' && (
                <>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => openRoleModal(skillMap.role.title, true)}
                  >
                    Analyze Skills (AI)
                  </button>
                  <select
                    aria-label="Assessment difficulty"
                    className="input-control"
                    style={{ width: 'auto', minHeight: 36, padding: '0.35rem 0.65rem' }}
                    value={assessmentDifficulty}
                    onChange={(e) => setAssessmentDifficulty(e.target.value)}
                  >
                    <option value="BEGINNER">Beginner</option>
                    <option value="INTERMEDIATE">Intermediate</option>
                    <option value="ADVANCED">Advanced</option>
                  </select>
                  <select
                    aria-label="Tasks per skill"
                    className="input-control"
                    style={{ width: 'auto', minHeight: 36, padding: '0.35rem 0.65rem' }}
                    value={tasksPerSkill}
                    onChange={(e) => setTasksPerSkill(Number(e.target.value))}
                  >
                    <option value={2}>2 tasks / skill</option>
                    <option value={3}>3 tasks / skill</option>
                  </select>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => handleGenerateAssessment(skillMap.role.id, true)}
                    disabled={generatingAssessmentForRoleId === skillMap.role.id}
                  >
                    {generatingAssessmentForRoleId === skillMap.role.id
                      ? 'Generating...'
                      : assessmentStatus?.ready
                        ? 'Top Up / Ensure Tasks'
                        : 'Generate Role Assessment'}
                  </button>
                </>
              )}
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => handleStartAssessment(skillMap.role.id)}
                disabled={startingRoleId === skillMap.role.id}
              >
                {startingRoleId === skillMap.role.id
                  ? 'Preparing & Starting...'
                  : 'Start Practical Assessment'}
              </button>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setSelectedRoleId(null)}
              >
                Close
              </button>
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
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.35rem', flexWrap: 'wrap', gap: '0.25rem' }}>
                  <span className="badge badge-neutral">{Number(s.weightPercent)}% Weight</span>
                  <span className={`badge ${categoryBadgeClass(s.category)}`}>{s.category}</span>
                </div>
                <h3 style={{ margin: '0.35rem 0', fontSize: '1.02rem' }}>{s.skillName}</h3>
                <div style={{ fontSize: '0.76rem', fontWeight: 700, color: 'var(--emerald-800)', marginBottom: '0.35rem' }}>
                  Importance: {s.importance} · Pass: {Number(s.demonstratedThreshold)}%
                </div>
                <p style={{ fontSize: '0.85rem', color: 'var(--text-muted)', margin: '0 0 0.5rem' }}>
                  {s.skillDescription}
                </p>
                {s.rationale && (
                  <p style={{ fontSize: '0.8rem', color: 'var(--emerald-900)', margin: '0 0 0.55rem', fontStyle: 'italic' }}>
                    Why it matters: {s.rationale}
                  </p>
                )}
                <div style={{ fontSize: '0.82rem', fontWeight: 600, color: 'var(--emerald-800)' }}>
                  {s.assessmentQuestionCount} assessment tasks · {s.practiceQuestionCount} practice drills
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* AI Role Analysis & Confirmation Screen Modal */}
      {showConfirmModal && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="custom-role-modal-title">
          <div className="card modal-card modal-card--wide">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem', gap: '0.5rem' }}>
              <h2 id="custom-role-modal-title" style={{ margin: 0, color: 'var(--emerald-900)', fontSize: '1.3rem' }}>
                {analyzedSkills.length > 0 ? 'Review AI-Analyzed Skill Map' : 'Create & Analyze Career Role'}
              </h2>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setShowConfirmModal(false)}
                disabled={creatingCustom || analyzing}
              >
                Close
              </button>
            </div>
            <p style={{ margin: '0 0 1rem', fontSize: '0.9rem', color: 'var(--text-muted)' }}>
              Analyze a role with AI, review the technical, foundational, and supporting skills (weights summing to 100%), and approve to persist in PostgreSQL.
            </p>

            {modalError && <div className="alert alert-error">{modalError}</div>}
            {analysisMeta?.notice && (
              <div className="alert alert-info" style={{ fontSize: '0.84rem' }}>
                <strong>[{analysisMeta.analysisSource}]</strong> {analysisMeta.notice}
              </div>
            )}

            <form onSubmit={handleConfirmSaveRole}>
              <div style={{ display: 'flex', gap: '0.6rem', alignItems: 'flex-end', flexWrap: 'wrap', marginBottom: '0.85rem' }}>
                <div style={{ flex: 1, minWidth: 220 }}>
                  <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                    Career Role Title *
                  </label>
                  <input
                    className="input"
                    type="text"
                    required
                    minLength={2}
                    maxLength={120}
                    value={customTitle}
                    onChange={(e) => setCustomTitle(e.target.value)}
                    placeholder="e.g., Machine Learning Engineer"
                  />
                </div>
                <button
                  type="button"
                  className="btn btn-secondary"
                  disabled={analyzing || creatingCustom}
                  onClick={() => runRoleAnalysis(customTitle, customTargetLevel, analyzedSkills.length > 0)}
                >
                  {analyzing
                    ? 'Analyzing with AI...'
                    : analyzedSkills.length > 0
                      ? 'Re-analyze with AI'
                      : 'Analyze Role with AI'}
                </button>
              </div>

              <div className="grid-2" style={{ gap: '0.75rem', marginBottom: '0.85rem' }}>
                <div>
                  <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                    Category
                  </label>
                  <select
                    className="input"
                    value={customCategory}
                    onChange={(e) => setCustomCategory(e.target.value)}
                  >
                    {ROLE_CATEGORIES.map((cat) => (
                      <option key={cat} value={cat}>{cat}</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                    Target Level
                  </label>
                  <select
                    className="input"
                    value={customTargetLevel}
                    onChange={(e) => setCustomTargetLevel(e.target.value)}
                  >
                    {TARGET_LEVELS.map((lvl) => (
                      <option key={lvl} value={lvl}>{lvl}</option>
                    ))}
                  </select>
                </div>
              </div>

              <div style={{ marginBottom: '0.9rem' }}>
                <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  Role Description
                </label>
                <textarea
                  className="input"
                  rows={2}
                  maxLength={1000}
                  value={customDescription}
                  onChange={(e) => setCustomDescription(e.target.value)}
                  placeholder="Describe the core responsibilities for this career role..."
                />
              </div>

              {analyzing && (
                <div className="alert alert-info">
                  Generating structured skill breakdown, categories, weights, and rationale...
                </div>
              )}

              {analyzedSkills.length > 0 ? (
                <div style={{ marginBottom: '1rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.6rem' }}>
                    <div>
                      <strong>Reviewed Skill Map ({analyzedSkills.length} skills)</strong>
                      <span style={{ marginLeft: '0.6rem', fontSize: '0.84rem', fontWeight: 700, color: Math.abs(totalAnalyzedWeight - 100) < 0.05 ? 'var(--status-demo-fg)' : 'var(--status-gap-fg)' }}>
                        Total Weight: {totalAnalyzedWeight.toFixed(1)}%
                      </span>
                    </div>
                    <div style={{ display: 'flex', gap: '0.45rem' }}>
                      <button type="button" className="btn btn-outline btn-sm" onClick={normalizeReviewedWeights}>
                        Normalize to 100%
                      </button>
                      <button type="button" className="btn btn-secondary btn-sm" onClick={addCustomSkillRow} disabled={analyzedSkills.length >= 12}>
                        + Add Skill
                      </button>
                    </div>
                  </div>

                  <div className="ai-skill-review-list">
                    {analyzedSkills.map((sk, idx) => (
                      <div key={idx} className="ai-skill-review-row">
                        <div className="ai-skill-review-top">
                          <input
                            className="input"
                            style={{ flex: 2, minWidth: 160 }}
                            type="text"
                            required
                            value={sk.name}
                            onChange={(e) => updateAnalyzedSkill(idx, 'name', e.target.value)}
                            placeholder="Skill name"
                          />
                          <select
                            className="input"
                            style={{ width: 'auto', minWidth: 130 }}
                            value={sk.category}
                            onChange={(e) => updateAnalyzedSkill(idx, 'category', e.target.value)}
                          >
                            {SKILL_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
                          </select>
                          <select
                            className="input"
                            style={{ width: 'auto', minWidth: 100 }}
                            value={sk.importance}
                            onChange={(e) => updateAnalyzedSkill(idx, 'importance', e.target.value)}
                          >
                            {SKILL_IMPORTANCES.map((imp) => <option key={imp} value={imp}>{imp}</option>)}
                          </select>
                          <input
                            className="input"
                            style={{ width: 78 }}
                            type="number"
                            min={1}
                            max={100}
                            step="0.5"
                            required
                            value={sk.weight}
                            onChange={(e) => updateAnalyzedSkill(idx, 'weight', e.target.value)}
                            aria-label="Weight percent"
                          />
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            onClick={() => removeAnalyzedSkill(idx)}
                            disabled={analyzedSkills.length <= 1}
                          >
                            Remove
                          </button>
                        </div>

                        <input
                          className="input"
                          style={{ marginTop: '0.45rem', fontSize: '0.85rem' }}
                          type="text"
                          required
                          value={sk.description}
                          onChange={(e) => updateAnalyzedSkill(idx, 'description', e.target.value)}
                          placeholder="Skill description"
                        />
                        <input
                          className="input"
                          style={{ marginTop: '0.35rem', fontSize: '0.82rem' }}
                          type="text"
                          value={sk.whyItMatters || ''}
                          onChange={(e) => updateAnalyzedSkill(idx, 'whyItMatters', e.target.value)}
                          placeholder="Why this skill matters for the role"
                        />
                      </div>
                    ))}
                  </div>
                </div>
              ) : (
                skillCatalog.length > 0 && (
                  <div style={{ marginBottom: '1rem' }}>
                    <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                      Or Pick Existing Skills Manually (Optional — or click &ldquo;Analyze Role with AI&rdquo; above)
                    </label>
                    <div className="role-chip-list">
                      {skillCatalog.map((skill) => {
                        const picked = selectedSkillIds.includes(skill.id);
                        return (
                          <button
                            key={skill.id}
                            type="button"
                            className={`role-chip ${picked ? 'active' : ''}`}
                            onClick={() => toggleSkillSelection(skill.id)}
                          >
                            {picked ? '✓ ' : ''}{skill.name}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                )
              )}

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem', marginTop: '1rem' }}>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setShowConfirmModal(false)}
                  disabled={creatingCustom || analyzing}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn btn-primary"
                  disabled={creatingCustom || analyzing}
                >
                  {creatingCustom
                    ? 'Saving to PostgreSQL...'
                    : analyzedSkills.length > 0
                      ? 'Approve & Save Skill Map'
                      : 'Confirm & Create Role'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
