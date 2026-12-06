-- SkillGap Simulator Database Schema
-- Compatible with MySQL 8.0+ and H2 (MODE=MySQL)

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    user_role VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
    auth_provider VARCHAR(20) NOT NULL DEFAULT 'LOCAL',
    google_sub VARCHAR(128) UNIQUE,
    profile_photo_url TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_user_role CHECK (user_role IN ('STUDENT', 'TRAINER'))
);

CREATE TABLE IF NOT EXISTS job_roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(80) NOT NULL UNIQUE,
    title VARCHAR(120) NOT NULL,
    normalized_title VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(60) NOT NULL DEFAULT 'Software Engineering',
    source_type VARCHAR(20) NOT NULL DEFAULT 'PREDEFINED',
    visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',
    is_popular BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id BIGINT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_roles_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT chk_role_source_type CHECK (source_type IN ('PREDEFINED', 'CUSTOM')),
    CONSTRAINT chk_role_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE'))
);

CREATE TABLE IF NOT EXISTS user_role_goals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    selected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_assessed_at TIMESTAMP NULL,
    CONSTRAINT fk_user_goals_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_goals_role FOREIGN KEY (role_id) REFERENCES job_roles(id) ON DELETE CASCADE,
    CONSTRAINT uq_user_role_goal UNIQUE (user_id, role_id),
    CONSTRAINT chk_goal_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE TABLE IF NOT EXISTS skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(20) NOT NULL DEFAULT 'TECHNICAL',
    source_type VARCHAR(20) NOT NULL DEFAULT 'SEEDED',
    CONSTRAINT chk_skill_category CHECK (category IN ('TECHNICAL', 'FOUNDATIONAL', 'SUPPORTING')),
    CONSTRAINT chk_skill_source_type CHECK (source_type IN ('SEEDED', 'AI_GENERATED'))
);

CREATE TABLE IF NOT EXISTS role_skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    weight_percent DECIMAL(5,2) NOT NULL DEFAULT 25.00,
    demonstrated_threshold DECIMAL(5,2) NOT NULL DEFAULT 75.00,
    min_questions INT NOT NULL DEFAULT 2,
    importance VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    rationale TEXT,
    priority_order INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_role_skills_role FOREIGN KEY (role_id) REFERENCES job_roles(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uq_role_skill UNIQUE (role_id, skill_id),
    CONSTRAINT chk_role_skill_importance CHECK (importance IN ('HIGH', 'MEDIUM', 'LOW'))
);

CREATE TABLE IF NOT EXISTS ai_role_analyses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cache_key VARCHAR(64) NOT NULL UNIQUE,
    normalized_role_name VARCHAR(120) NOT NULL,
    provider_name VARCHAR(40) NOT NULL,
    model_name VARCHAR(80) NOT NULL,
    validated_payload_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    latency_ms BIGINT NOT NULL DEFAULT 0,
    created_by_user_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_analysis_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    skill_id BIGINT NOT NULL,
    role_id BIGINT NULL,
    title VARCHAR(180) NOT NULL,
    normalized_title VARCHAR(180),
    prompt TEXT NOT NULL,
    instructions TEXT,
    hints TEXT,
    question_type VARCHAR(30) NOT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'EASY',
    source_type VARCHAR(20) NOT NULL DEFAULT 'SEEDED',
    starter_code TEXT,
    evaluation_config_json TEXT NOT NULL,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 10.00,
    is_practice_only BOOLEAN NOT NULL DEFAULT FALSE,
    explanation TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_questions_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT fk_questions_role FOREIGN KEY (role_id) REFERENCES job_roles(id) ON DELETE SET NULL,
    CONSTRAINT chk_question_type CHECK (question_type IN ('CONCEPT_CHECK', 'DEBUGGING', 'SQL_TASK', 'CODING_TASK', 'SCENARIO_TASK', 'CONFIG_COMMAND_TASK')),
    CONSTRAINT chk_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT chk_question_source_type CHECK (source_type IN ('SEEDED', 'AI_GENERATED'))
);

CREATE TABLE IF NOT EXISTS assessment_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    attempt_number INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    overall_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    readiness_label VARCHAR(60),
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    CONSTRAINT fk_attempts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_attempts_role FOREIGN KEY (role_id) REFERENCES job_roles(id) ON DELETE CASCADE,
    CONSTRAINT chk_attempt_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED'))
);

CREATE TABLE IF NOT EXISTS attempt_questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    display_order INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_aq_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id) ON DELETE CASCADE,
    CONSTRAINT fk_aq_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE,
    CONSTRAINT uq_attempt_question_snapshot UNIQUE (attempt_id, question_id)
);

CREATE TABLE IF NOT EXISTS question_submissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    submitted_answer TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    earned_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 10.00,
    evaluation_feedback TEXT,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_submissions_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id) ON DELETE CASCADE,
    CONSTRAINT fk_submissions_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE,
    CONSTRAINT uq_attempt_question UNIQUE (attempt_id, question_id)
);

CREATE TABLE IF NOT EXISTS skill_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    questions_attempted INT NOT NULL DEFAULT 0,
    questions_total INT NOT NULL DEFAULT 0,
    earned_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    percentage DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    proficiency_status VARCHAR(30) NOT NULL DEFAULT 'UNTESTED',
    CONSTRAINT fk_skill_results_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id) ON DELETE CASCADE,
    CONSTRAINT fk_skill_results_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uq_attempt_skill UNIQUE (attempt_id, skill_id),
    CONSTRAINT chk_proficiency_status CHECK (proficiency_status IN ('DEMONSTRATED', 'NEEDS_IMPROVEMENT', 'UNTESTED'))
);

CREATE TABLE IF NOT EXISTS attempt_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    recommended_question_id BIGINT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    reason TEXT NOT NULL,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_rec_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_question FOREIGN KEY (recommended_question_id) REFERENCES questions(id) ON DELETE SET NULL,
    CONSTRAINT chk_rec_priority CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW'))
);

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS learning_roadmaps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    attempt_id BIGINT NOT NULL,
    version_number INT NOT NULL DEFAULT 1,
    title VARCHAR(180) NOT NULL,
    summary TEXT NOT NULL,
    generation_source VARCHAR(30) NOT NULL DEFAULT 'DETERMINISTIC',
    ai_provider VARCHAR(60),
    ai_model VARCHAR(80),
    total_estimated_minutes INT NOT NULL DEFAULT 0,
    adaptation_summary_json TEXT,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_roadmap_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_roadmap_role FOREIGN KEY (role_id) REFERENCES job_roles(id) ON DELETE CASCADE,
    CONSTRAINT fk_roadmap_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS roadmap_modules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    roadmap_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    module_order INT NOT NULL DEFAULT 1,
    title VARCHAR(200) NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    proficiency_status VARCHAR(30) NOT NULL DEFAULT 'UNTESTED',
    skill_score_percent DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    attempted_tasks_count INT NOT NULL DEFAULT 0,
    skipped_tasks_count INT NOT NULL DEFAULT 0,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    estimated_minutes INT NOT NULL DEFAULT 60,
    prerequisite_skill_codes_json TEXT NOT NULL,
    prerequisites_summary TEXT,
    learning_objectives_json TEXT NOT NULL,
    learning_topics_json TEXT NOT NULL,
    practice_exercises_json TEXT NOT NULL,
    practical_assignment TEXT NOT NULL,
    completion_criteria_json TEXT NOT NULL,
    previous_score_percent DECIMAL(5,2),
    previous_proficiency_status VARCHAR(30),
    adaptation_action VARCHAR(40),
    adaptation_reason TEXT,
    CONSTRAINT fk_rm_roadmap FOREIGN KEY (roadmap_id) REFERENCES learning_roadmaps(id) ON DELETE CASCADE,
    CONSTRAINT fk_rm_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT chk_rm_priority CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_rm_proficiency CHECK (proficiency_status IN ('DEMONSTRATED', 'NEEDS_IMPROVEMENT', 'UNTESTED')),
    CONSTRAINT chk_rm_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED'))
);

CREATE TABLE IF NOT EXISTS learning_resources (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    resource_type VARCHAR(30) NOT NULL DEFAULT 'DOCUMENTATION',
    provider VARCHAR(80),
    url VARCHAR(500),
    url_verified BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT NOT NULL,
    content_body TEXT,
    estimated_minutes INT NOT NULL DEFAULT 20,
    CONSTRAINT fk_lr_module FOREIGN KEY (module_id) REFERENCES roadmap_modules(id) ON DELETE CASCADE,
    CONSTRAINT chk_lr_type CHECK (resource_type IN (
        'DOCUMENTATION', 'ARTICLE', 'VIDEO', 'INTERACTIVE_LAB', 'CHEATSHEET',
        'WRITTEN_EXPLANATION', 'CONCEPT_SUMMARY', 'CODE_EXAMPLE', 'PRACTICE_EXERCISE'
    ))
);

CREATE TABLE IF NOT EXISTS module_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    started_at TIMESTAMP NULL,
    completed_criteria_json TEXT NOT NULL,
    studied_resource_ids_json TEXT NOT NULL,
    time_spent_seconds INT NOT NULL DEFAULT 0,
    assignment_notes TEXT,
    completed_at TIMESTAMP NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mp_module FOREIGN KEY (module_id) REFERENCES roadmap_modules(id) ON DELETE CASCADE,
    CONSTRAINT fk_mp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_module_user_progress UNIQUE (module_id, user_id),
    CONSTRAINT chk_mp_status CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED'))
);

CREATE TABLE IF NOT EXISTS module_exercises (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NOT NULL,
    exercise_order INT NOT NULL DEFAULT 1,
    title VARCHAR(180) NOT NULL,
    prompt TEXT NOT NULL,
    instructions TEXT,
    hints TEXT,
    question_type VARCHAR(30) NOT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    starter_code TEXT,
    evaluation_config_json TEXT NOT NULL,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 10.00,
    explanation TEXT,
    linked_question_id BIGINT NULL,
    CONSTRAINT fk_me_module FOREIGN KEY (module_id) REFERENCES roadmap_modules(id) ON DELETE CASCADE,
    CONSTRAINT fk_me_question FOREIGN KEY (linked_question_id) REFERENCES questions(id) ON DELETE SET NULL,
    CONSTRAINT chk_me_type CHECK (question_type IN ('CONCEPT_CHECK', 'DEBUGGING', 'SQL_TASK', 'CODING_TASK', 'SCENARIO_TASK', 'CONFIG_COMMAND_TASK')),
    CONSTRAINT chk_me_diff CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED'))
);

CREATE TABLE IF NOT EXISTS module_exercise_submissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    exercise_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    submitted_answer TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    earned_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 10.00,
    evaluation_feedback TEXT,
    attempt_count INT NOT NULL DEFAULT 1,
    time_spent_seconds INT NOT NULL DEFAULT 0,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mes_exercise FOREIGN KEY (exercise_id) REFERENCES module_exercises(id) ON DELETE CASCADE,
    CONSTRAINT fk_mes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_exercise_user UNIQUE (exercise_id, user_id)
);

CREATE TABLE IF NOT EXISTS module_mini_projects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NOT NULL UNIQUE,
    title VARCHAR(180) NOT NULL,
    problem_statement TEXT NOT NULL,
    requirements_json TEXT NOT NULL,
    expected_deliverables_json TEXT NOT NULL,
    evaluation_criteria_json TEXT NOT NULL,
    hints TEXT,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 20.00,
    CONSTRAINT fk_mmp_module FOREIGN KEY (module_id) REFERENCES roadmap_modules(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS mini_project_submissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mini_project_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    submission_text TEXT NOT NULL,
    artifact_url VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    earned_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    max_score DECIMAL(5,2) NOT NULL DEFAULT 20.00,
    passed BOOLEAN NOT NULL DEFAULT FALSE,
    evaluation_feedback TEXT,
    time_spent_seconds INT NOT NULL DEFAULT 0,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mps_project FOREIGN KEY (mini_project_id) REFERENCES module_mini_projects(id) ON DELETE CASCADE,
    CONSTRAINT fk_mps_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_miniproject_user UNIQUE (mini_project_id, user_id),
    CONSTRAINT chk_mps_status CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'SUBMITTED', 'COMPLETED'))
);

CREATE TABLE IF NOT EXISTS job_description_analyses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_role_id BIGINT NULL,
    job_title VARCHAR(180) NOT NULL,
    company_name VARCHAR(140),
    experience_expectations VARCHAR(160),
    original_description TEXT NOT NULL,
    extracted_requirements_json TEXT NOT NULL,
    comparison_results_json TEXT NOT NULL,
    job_readiness_score DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    general_readiness_score DECIMAL(5,2),
    requirement_coverage_percent DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    analysis_source VARCHAR(30) NOT NULL DEFAULT 'DETERMINISTIC',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_jda_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_jda_role FOREIGN KEY (target_role_id) REFERENCES job_roles(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS job_description_skill_matches (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    analysis_id BIGINT NOT NULL,
    skill_name VARCHAR(150) NOT NULL,
    requirement_type VARCHAR(20) NOT NULL DEFAULT 'REQUIRED',
    matched_skill_id BIGINT NULL,
    match_status VARCHAR(30) NOT NULL DEFAULT 'NOT_YET_EVALUATED',
    assessment_score_percent DECIMAL(5,2),
    requirement_weight DECIMAL(5,2) NOT NULL DEFAULT 2.00,
    evidence_note TEXT NOT NULL,
    CONSTRAINT fk_jdsm_analysis FOREIGN KEY (analysis_id) REFERENCES job_description_analyses(id) ON DELETE CASCADE,
    CONSTRAINT fk_jdsm_skill FOREIGN KEY (matched_skill_id) REFERENCES skills(id) ON DELETE SET NULL,
    CONSTRAINT chk_jdsm_req_type CHECK (requirement_type IN ('REQUIRED', 'PREFERRED', 'TOOL')),
    CONSTRAINT chk_jdsm_status CHECK (match_status IN ('DEMONSTRATED', 'NEEDS_IMPROVEMENT', 'UNTESTED', 'NOT_YET_EVALUATED'))
);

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

CREATE TABLE IF NOT EXISTS user_accomplishments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    category VARCHAR(40) NOT NULL,
    description VARCHAR(500) NOT NULL,
    accomplishment_date DATE NOT NULL,
    tags_json TEXT NOT NULL,
    result VARCHAR(120),
    external_url VARCHAR(500),
    certificate_url TEXT,
    is_highlighted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ua_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_ua_category CHECK (category IN (
        'COMPLETED_COURSE',
        'CERTIFICATION',
        'HACKATHON_COMPETITION',
        'AWARD_ACHIEVEMENT',
        'INTERNSHIP_EXPERIENCE',
        'COMPLETED_PROJECT',
        'LEARNING_MILESTONE'
    ))
);

CREATE INDEX IF NOT EXISTS idx_user_accomplishments_user_date ON user_accomplishments (user_id, accomplishment_date, id);
