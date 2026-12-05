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
    CODING_TASK: 'Java Coding',
  };
  return <span className="badge badge-neutral">{labels[type] || type}</span>;
}
