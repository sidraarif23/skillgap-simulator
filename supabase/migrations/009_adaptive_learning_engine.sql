-- Adaptive learning engine metadata: roadmap adaptation summary and module change rationale

ALTER TABLE learning_roadmaps ADD COLUMN IF NOT EXISTS adaptation_summary_json TEXT;

ALTER TABLE roadmap_modules ADD COLUMN IF NOT EXISTS previous_score_percent DECIMAL(5,2);
ALTER TABLE roadmap_modules ADD COLUMN IF NOT EXISTS previous_proficiency_status VARCHAR(30);
ALTER TABLE roadmap_modules ADD COLUMN IF NOT EXISTS adaptation_action VARCHAR(40);
ALTER TABLE roadmap_modules ADD COLUMN IF NOT EXISTS adaptation_reason TEXT;
