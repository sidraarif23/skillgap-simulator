-- Performance audit indexes for high-frequency queries across attempts, questions, roadmaps, and job analyses

CREATE INDEX IF NOT EXISTS idx_attempts_user_role_num ON assessment_attempts (user_id, role_id, attempt_number);
CREATE INDEX IF NOT EXISTS idx_attempts_user_status ON assessment_attempts (user_id, status);
CREATE INDEX IF NOT EXISTS idx_questions_skill_practice ON questions (skill_id, is_practice_only);
CREATE INDEX IF NOT EXISTS idx_questions_role ON questions (role_id);
CREATE INDEX IF NOT EXISTS idx_rec_attempt ON attempt_recommendations (attempt_id);
CREATE INDEX IF NOT EXISTS idx_roadmaps_user_role_current ON learning_roadmaps (user_id, role_id, is_current);
CREATE INDEX IF NOT EXISTS idx_roadmap_modules_roadmap_order ON roadmap_modules (roadmap_id, module_order);
CREATE INDEX IF NOT EXISTS idx_module_exercises_module_order ON module_exercises (module_id, exercise_order);
CREATE INDEX IF NOT EXISTS idx_jd_analyses_user_created ON job_description_analyses (user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_jd_matches_analysis ON job_description_skill_matches (analysis_id);
