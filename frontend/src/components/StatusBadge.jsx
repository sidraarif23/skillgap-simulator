export function ProficiencyBadge({ status }) {
  if (status === 'DEMONSTRATED') {
    return <span className="badge badge-demonstrated">Demonstrated</span>;
  }
  if (status === 'NEEDS_IMPROVEMENT') {
    return <span className="badge badge-needs-improvement">Needs Improvement</span>;
  }
  return <span className="badge badge-untested">Untested</span>;
}

export function QuestionTypeBadge({ type }) {
  const labels = {
    CONCEPT_CHECK: 'Concept Check',
    DEBUGGING: 'Debugging',
    SQL_TASK: 'SQL Task',
    CODING_TASK: 'Coding Task',
    SCENARIO_TASK: 'Scenario Problem',
    CONFIG_COMMAND_TASK: 'Config / Command',
  };
  return <span className="badge badge-neutral">{labels[type] || type}</span>;
}

export function DifficultyBadge({ difficulty, label }) {
  const normalized = (difficulty || '').toUpperCase();
  const display =
    label ||
    {
      EASY: 'Beginner',
      BEGINNER: 'Beginner',
      MEDIUM: 'Intermediate',
      INTERMEDIATE: 'Intermediate',
      HARD: 'Advanced',
      ADVANCED: 'Advanced',
    }[normalized] ||
    difficulty ||
    'Intermediate';

  const tone =
    display === 'Beginner'
      ? 'badge-demonstrated'
      : display === 'Advanced'
        ? 'badge-needs-improvement'
        : 'badge-untested';

  return <span className={`badge ${tone}`}>{display}</span>;
}

export function PriorityBadge({ priority }) {
  const normalized = (priority || 'MEDIUM').toUpperCase();
  if (normalized === 'HIGH') {
    return <span className="badge badge-needs-improvement">High Priority</span>;
  }
  if (normalized === 'LOW') {
    return <span className="badge badge-demonstrated">Low Priority</span>;
  }
  return <span className="badge badge-untested">Medium Priority</span>;
}

export function ModuleStatusBadge({ status }) {
  if (status === 'COMPLETED') {
    return <span className="badge badge-demonstrated">Completed</span>;
  }
  if (status === 'IN_PROGRESS') {
    return <span className="badge badge-needs-improvement">In Progress</span>;
  }
  return <span className="badge badge-untested">Not Started</span>;
}

export function SkillMatchBadge({ status }) {
  if (status === 'DEMONSTRATED') {
    return <span className="badge badge-demonstrated">Demonstrated</span>;
  }
  if (status === 'NEEDS_IMPROVEMENT') {
    return <span className="badge badge-needs-improvement">Needs Improvement</span>;
  }
  if (status === 'UNTESTED') {
    return <span className="badge badge-untested">Untested</span>;
  }
  return <span className="badge badge-danger">Not Yet Evaluated</span>;
}
