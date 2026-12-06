import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { DifficultyBadge, QuestionTypeBadge } from '../components/StatusBadge';

export default function AssessmentPage() {
  const { attemptId } = useParams();
  const navigate = useNavigate();

  const [attempt, setAttempt] = useState(null);
  const [schemaInfo, setSchemaInfo] = useState(null);
  const [activeIndex, setActiveIndex] = useState(0);
  const [answersByQuestion, setAnswersByQuestion] = useState({});
  const [feedbackByQuestion, setFeedbackByQuestion] = useState({});
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [completing, setCompleting] = useState(false);
  const [showHint, setShowHint] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        const [attemptData, schemaData] = await Promise.all([
          api.getAttempt(attemptId),
          api.getSqlSandboxSchema(),
        ]);
        if (!active) return;

        if (attemptData.status === 'COMPLETED') {
          navigate(`/attempts/${attemptId}/report`, { replace: true });
          return;
        }

        setAttempt(attemptData);
        setSchemaInfo(schemaData);

        const initialAnswers = {};
        const initialFeedback = {};
        attemptData.questions.forEach((q) => {
          if (q.questionType !== 'CONCEPT_CHECK' && q.starterCode) {
            initialAnswers[q.id] = q.starterCode;
          }
        });
        attemptData.submissions.forEach((sub) => {
          initialAnswers[sub.questionId] = sub.submittedAnswer;
          initialFeedback[sub.questionId] = {
            correct: sub.correct,
            earnedScore: sub.earnedScore,
            maxScore: sub.maxScore,
            feedback: sub.evaluationFeedback,
          };
        });
        setAnswersByQuestion(initialAnswers);
        setFeedbackByQuestion(initialFeedback);
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => { active = false; };
  }, [attemptId, navigate]);

  const currentQuestion = useMemo(() => {
    if (!attempt?.questions?.length) return null;
    return attempt.questions[activeIndex] || attempt.questions[0];
  }, [attempt, activeIndex]);

  useEffect(() => {
    setShowHint(false);
  }, [activeIndex]);

  const answeredCount = Object.keys(feedbackByQuestion).length;

  const handleAnswerChange = (questionId, value) => {
    setAnswersByQuestion((prev) => ({ ...prev, [questionId]: value }));
  };

  const handleSubmitCurrent = async () => {
    if (!currentQuestion) return;
    const answer = (answersByQuestion[currentQuestion.id] || '').trim();
    if (!answer) {
      setError('Please enter or select an answer before submitting.');
      return;
    }
    setError('');
    setSubmitting(true);
    try {
      const res = await api.submitAnswer(attemptId, currentQuestion.id, answer);
      setFeedbackByQuestion((prev) => ({
        ...prev,
        [currentQuestion.id]: {
          correct: res.correct,
          earnedScore: res.earnedScore,
          maxScore: res.maxScore,
          feedback: res.feedback,
        },
      }));
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleCompleteAssessment = async () => {
    setError('');
    setCompleting(true);
    try {
      await api.completeAttempt(attemptId);
      navigate(`/attempts/${attemptId}/report`);
    } catch (err) {
      setError(err.message);
      setCompleting(false);
    }
  };

  if (loading) {
    return <div className="card">Loading assessment workspace...</div>;
  }

  if (!attempt || !currentQuestion) {
    return <div className="alert alert-error">{error || 'Assessment questions unavailable.'}</div>;
  }

  const currentFeedback = feedbackByQuestion[currentQuestion.id];
  const currentValue = answersByQuestion[currentQuestion.id] || '';

  return (
    <div>
      <div className="card" style={{ marginBottom: '1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
        <div>
          <h1 style={{ margin: 0, fontSize: '1.35rem', color: 'var(--emerald-900)' }}>
            {attempt.roleTitle} — Attempt #{attempt.attemptNumber}
          </h1>
          <p style={{ margin: '0.2rem 0 0', fontSize: '0.88rem', color: 'var(--text-muted)' }}>
            Evaluated tasks: <strong>{answeredCount}</strong> / {attempt.questions.length} (Skipped skills are marked <strong>Untested</strong> in your report)
          </p>
        </div>
        <button
          type="button"
          className="btn btn-primary"
          onClick={handleCompleteAssessment}
          disabled={completing}
        >
          {completing ? 'Generating Skill Report...' : 'Finish & Generate Skill Report'}
        </button>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      <div className="assessment-layout">
        <aside className="card" style={{ padding: '1rem' }}>
          <h3 style={{ margin: '0 0 0.75rem', fontSize: '0.98rem' }}>Assessment Tasks</h3>
          {attempt.questions.map((q, idx) => {
            const sub = feedbackByQuestion[q.id];
            return (
              <button
                key={q.id}
                type="button"
                className={`question-nav-item ${idx === activeIndex ? 'active' : ''}`}
                onClick={() => { setError(''); setActiveIndex(idx); }}
              >
                <div style={{ overflow: 'hidden' }}>
                  <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>{q.skillName}</div>
                  <div style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                    {idx + 1}. {q.title}
                  </div>
                </div>
                {sub ? (
                  <span className={`badge ${sub.correct ? 'badge-demonstrated' : 'badge-needs-improvement'}`}>
                    {Number(sub.earnedScore)}/{Number(sub.maxScore)}
                  </span>
                ) : (
                  <span className="badge badge-untested">New</span>
                )}
              </button>
            );
          })}
        </aside>

        <section className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem' }}>
            <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center', flexWrap: 'wrap' }}>
              <span className="badge badge-neutral">{currentQuestion.skillName}</span>
              <QuestionTypeBadge type={currentQuestion.questionType} />
              <DifficultyBadge difficulty={currentQuestion.difficulty} label={currentQuestion.difficultyLabel} />
            </div>
            <span style={{ fontWeight: 700, fontSize: '0.9rem', color: 'var(--emerald-900)' }}>
              Max Score: {Number(currentQuestion.maxScore)} pts
            </span>
          </div>

          <h2 style={{ margin: '0.85rem 0 0.45rem' }}>{currentQuestion.title}</h2>
          <p style={{ margin: '0 0 0.75rem' }}>{currentQuestion.prompt}</p>

          {currentQuestion.instructions && (
            <div className="alert alert-info" style={{ fontSize: '0.86rem', marginBottom: '0.75rem' }}>
              <strong>Instructions:</strong> {currentQuestion.instructions}
            </div>
          )}

          {currentQuestion.hints && (
            <div style={{ marginBottom: '0.75rem' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setShowHint((prev) => !prev)}
              >
                {showHint ? 'Hide Hint' : 'Show Hint'}
              </button>
              {showHint && (
                <div className="alert alert-info" style={{ fontSize: '0.85rem', marginTop: '0.5rem', marginBottom: 0 }}>
                  <strong>Hint:</strong> {currentQuestion.hints}
                </div>
              )}
            </div>
          )}

          {currentQuestion.questionType === 'CONCEPT_CHECK' && currentQuestion.starterCode && (
            <pre className="code-block">{currentQuestion.starterCode}</pre>
          )}

          {currentQuestion.questionType === 'SQL_TASK' && schemaInfo?.tables && (
            <div className="alert alert-info" style={{ fontSize: '0.84rem' }}>
              <strong>SQL Sandbox Tables (Read-only SELECT):</strong>
              <ul style={{ margin: '0.35rem 0 0', paddingLeft: '1.2rem' }}>
                {schemaInfo.tables.map((t) => (
                  <li key={t.name}>
                    <code>{t.name}</code>: {t.columns.join(', ')}
                  </li>
                ))}
              </ul>
            </div>
          )}

          {currentQuestion.questionType === 'CONCEPT_CHECK' ? (
            <div style={{ marginTop: '0.75rem' }}>
              {currentQuestion.options.map((opt) => (
                <label
                  key={opt.key}
                  className={`option-card ${currentValue === opt.key ? 'selected' : ''}`}
                >
                  <input
                    type="radio"
                    name={`q-${currentQuestion.id}`}
                    value={opt.key}
                    checked={currentValue === opt.key}
                    onChange={() => handleAnswerChange(currentQuestion.id, opt.key)}
                  />
                  <span>
                    <strong>{opt.key}.</strong> {opt.text}
                  </span>
                </label>
              ))}
            </div>
          ) : (
            <div>
              <label style={{ display: 'block', fontWeight: 600, marginBottom: '0.4rem', fontSize: '0.9rem' }}>
                {currentQuestion.questionType === 'SQL_TASK'
                  ? 'Your SQL SELECT Query'
                  : currentQuestion.questionType === 'SCENARIO_TASK'
                    ? 'Your Architectural / Operational Response'
                    : currentQuestion.questionType === 'CONFIG_COMMAND_TASK'
                      ? 'Your CLI Command / Configuration'
                      : currentQuestion.questionType === 'DEBUGGING'
                        ? 'Your Fixed Code'
                        : 'Your Code Solution'}
              </label>
              <textarea
                className="code-editor"
                value={currentValue}
                onChange={(e) => handleAnswerChange(currentQuestion.id, e.target.value)}
                spellCheck={false}
              />
            </div>
          )}

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '1rem', flexWrap: 'wrap', gap: '0.75rem' }}>
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={activeIndex === 0}
                onClick={() => setActiveIndex((i) => Math.max(0, i - 1))}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={activeIndex >= attempt.questions.length - 1}
                onClick={() => setActiveIndex((i) => Math.min(attempt.questions.length - 1, i + 1))}
              >
                Next
              </button>
            </div>

            <button
              type="button"
              className="btn btn-primary"
              onClick={handleSubmitCurrent}
              disabled={submitting}
            >
              {submitting ? 'Evaluating...' : currentFeedback ? 'Re-submit & Evaluate' : 'Submit & Evaluate'}
            </button>
          </div>

          {currentFeedback && (
            <div
              className={`alert ${currentFeedback.correct ? 'alert-success' : 'alert-info'}`}
              style={{ marginTop: '1rem', marginBottom: 0 }}
            >
              <div style={{ fontWeight: 700, marginBottom: '0.25rem' }}>
                {currentFeedback.correct ? 'Passed' : 'Evaluated'} — Score: {Number(currentFeedback.earnedScore)} / {Number(currentFeedback.maxScore)}
              </div>
              <div>{currentFeedback.feedback}</div>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
