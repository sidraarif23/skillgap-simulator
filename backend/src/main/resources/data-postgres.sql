-- Core Reference Data for SkillGap Simulator (PostgreSQL / Supabase)
-- Preserves JAVA_INTERN first and seeds popular predefined career roles & skills idempotently.

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'JAVA_INTERN', 'Java Developer Intern', 'java developer intern',
       'Entry-level backend internship focused on core Java syntax, OOP design, SQL querying, and fundamental data structures.',
       'Backend', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'JAVA_INTERN');

UPDATE job_roles
SET normalized_title = 'java developer intern',
    category = 'Backend',
    source_type = 'PREDEFINED',
    visibility = 'PUBLIC',
    is_popular = TRUE
WHERE code = 'JAVA_INTERN';

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'JAVA_DEVELOPER', 'Java Developer', 'java developer',
       'Builds scalable backend applications and microservices using core Java, OOP architecture, REST APIs, and relational databases.',
       'Backend', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'JAVA_DEVELOPER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'PYTHON_DEVELOPER', 'Python Developer', 'python developer',
       'Develops backend services, automation scripts, and data-backed applications using Python, clean APIs, and structured data handling.',
       'Backend', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'PYTHON_DEVELOPER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'FULL_STACK_DEVELOPER', 'Full Stack Developer', 'full stack developer',
       'Delivers end-to-end web applications spanning responsive UI components, RESTful backend services, and database persistence.',
       'Full Stack', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'FULL_STACK_DEVELOPER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'DATA_ANALYST', 'Data Analyst', 'data analyst',
       'Transforms raw relational datasets into actionable insights using SQL querying, statistical analysis, and structured data reasoning.',
       'Data & AI', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'DATA_ANALYST');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'ML_ENGINEER', 'Machine Learning Engineer', 'machine learning engineer',
       'Designs, trains, and deploys machine learning pipelines using Python, applied statistics, data engineering, and algorithmic problem solving.',
       'Data & AI', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'ML_ENGINEER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'CYBERSECURITY_ANALYST', 'Cybersecurity Analyst', 'cybersecurity analyst',
       'Protects systems and applications through network security, vulnerability assessment, secure coding practices, and incident triage.',
       'Security', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'CYBERSECURITY_ANALYST');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'DEVOPS_ENGINEER', 'DevOps Engineer', 'devops engineer',
       'Automates build, test, containerization, and deployment pipelines across Linux servers and cloud infrastructure.',
       'Cloud & DevOps', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'DEVOPS_ENGINEER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'CLOUD_ENGINEER', 'Cloud Engineer', 'cloud engineer',
       'Architects and operates resilient cloud workloads, networking, storage, and automated infrastructure deployments.',
       'Cloud & DevOps', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'CLOUD_ENGINEER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'BACKEND_DEVELOPER', 'Backend Developer', 'backend developer',
       'Designs server-side APIs, data models, caching, and business logic with strong reliability and database performance.',
       'Backend', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'BACKEND_DEVELOPER');

INSERT INTO job_roles (code, title, normalized_title, description, category, source_type, visibility, is_popular, is_active)
SELECT 'FRONTEND_DEVELOPER', 'Frontend Developer', 'frontend developer',
       'Builds accessible, responsive, interactive browser interfaces with modern JavaScript, component state, and API integration.',
       'Frontend', 'PREDEFINED', 'PUBLIC', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'FRONTEND_DEVELOPER');

-- Core + Expanded Predefined Skills
INSERT INTO skills (code, name, description)
SELECT 'JAVA_FUNDAMENTALS', 'Java Fundamentals',
       'Variables, control flow, strings, loops, exception handling, and core standard library behavior.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'JAVA_FUNDAMENTALS');

INSERT INTO skills (code, name, description)
SELECT 'OOP', 'Object-Oriented Programming',
       'Encapsulation, inheritance, polymorphism, abstraction, interfaces, and constructor design.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'OOP');

INSERT INTO skills (code, name, description)
SELECT 'SQL', 'SQL & Relational Queries',
       'Filtering, sorting, aggregations, GROUP BY, JOINs, and relational data retrieval.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'SQL');

INSERT INTO skills (code, name, description)
SELECT 'DATA_STRUCTURES', 'Basic Data Structures',
       'Arrays, lists, sets, maps, stacks, queues, time complexity, and basic searching algorithms.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'DATA_STRUCTURES');

INSERT INTO skills (code, name, description)
SELECT 'APIS_REST', 'REST APIs & Web Services',
       'HTTP semantics, REST endpoint design, request validation, status codes, and JSON contracts.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'APIS_REST');

INSERT INTO skills (code, name, description)
SELECT 'PYTHON_FUNDAMENTALS', 'Python Fundamentals',
       'Python syntax, data types, comprehensions, functions, modules, and error handling.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'PYTHON_FUNDAMENTALS');

INSERT INTO skills (code, name, description)
SELECT 'WEB_FRONTEND', 'HTML, CSS & JavaScript',
       'Semantic markup, responsive CSS layouts, DOM events, async fetch, and component state.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'WEB_FRONTEND');

INSERT INTO skills (code, name, description)
SELECT 'STATISTICS_BI', 'Statistics & Data Analysis',
       'Descriptive statistics, data cleaning, KPI aggregation, and exploratory data interpretation.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'STATISTICS_BI');

INSERT INTO skills (code, name, description)
SELECT 'ML_FOUNDATIONS', 'Machine Learning Foundations',
       'Supervised/unsupervised learning, feature engineering, model evaluation, and overfitting prevention.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'ML_FOUNDATIONS');

INSERT INTO skills (code, name, description)
SELECT 'SECURITY_FUNDAMENTALS', 'Security Fundamentals',
       'Authentication, OWASP Top 10 risks, encryption basics, access control, and threat analysis.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'SECURITY_FUNDAMENTALS');

INSERT INTO skills (code, name, description)
SELECT 'LINUX_NETWORKING', 'Linux & Networking',
       'Shell commands, process management, TCP/IP, DNS, HTTP/TLS, and troubleshooting.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'LINUX_NETWORKING');

INSERT INTO skills (code, name, description)
SELECT 'CICD_CONTAINERS', 'CI/CD & Containers',
       'Git workflows, automated testing pipelines, Docker containers, and deployment automation.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'CICD_CONTAINERS');

INSERT INTO skills (code, name, description)
SELECT 'CLOUD_ARCHITECTURE', 'Cloud Infrastructure & Services',
       'Compute, managed storage/databases, IAM policies, monitoring, and scalable cloud design.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'CLOUD_ARCHITECTURE');

INSERT INTO skills (code, name, description)
SELECT 'SYSTEM_DESIGN', 'Backend Architecture & Design',
       'Service layering, caching, concurrency basics, schema modeling, and reliability patterns.'
WHERE NOT EXISTS (SELECT 1 FROM skills WHERE code = 'SYSTEM_DESIGN');

-- Role <-> Skill Mappings (4 skills x 25% per role = 100%)
-- 1. Java Developer Intern (original MVP mapping preserved)
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'JAVA_INTERN' AND s.code IN ('JAVA_FUNDAMENTALS', 'OOP', 'SQL', 'DATA_STRUCTURES')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 2. Java Developer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'JAVA_DEVELOPER' AND s.code IN ('JAVA_FUNDAMENTALS', 'OOP', 'SQL', 'APIS_REST')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 3. Python Developer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'PYTHON_DEVELOPER' AND s.code IN ('PYTHON_FUNDAMENTALS', 'DATA_STRUCTURES', 'SQL', 'APIS_REST')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 4. Full Stack Developer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'FULL_STACK_DEVELOPER' AND s.code IN ('WEB_FRONTEND', 'APIS_REST', 'SQL', 'DATA_STRUCTURES')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 5. Data Analyst
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'DATA_ANALYST' AND s.code IN ('SQL', 'STATISTICS_BI', 'PYTHON_FUNDAMENTALS', 'DATA_STRUCTURES')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 6. Machine Learning Engineer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'ML_ENGINEER' AND s.code IN ('PYTHON_FUNDAMENTALS', 'ML_FOUNDATIONS', 'STATISTICS_BI', 'DATA_STRUCTURES')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 7. Cybersecurity Analyst
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'CYBERSECURITY_ANALYST' AND s.code IN ('SECURITY_FUNDAMENTALS', 'LINUX_NETWORKING', 'SQL', 'PYTHON_FUNDAMENTALS')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 8. DevOps Engineer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'DEVOPS_ENGINEER' AND s.code IN ('LINUX_NETWORKING', 'CICD_CONTAINERS', 'CLOUD_ARCHITECTURE', 'PYTHON_FUNDAMENTALS')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 9. Cloud Engineer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'CLOUD_ENGINEER' AND s.code IN ('CLOUD_ARCHITECTURE', 'LINUX_NETWORKING', 'SECURITY_FUNDAMENTALS', 'CICD_CONTAINERS')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 10. Backend Developer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'BACKEND_DEVELOPER' AND s.code IN ('OOP', 'APIS_REST', 'SQL', 'SYSTEM_DESIGN')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

-- 11. Frontend Developer
INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2 FROM job_roles r, skills s
WHERE r.code = 'FRONTEND_DEVELOPER' AND s.code IN ('WEB_FRONTEND', 'APIS_REST', 'DATA_STRUCTURES', 'SECURITY_FUNDAMENTALS')
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);
