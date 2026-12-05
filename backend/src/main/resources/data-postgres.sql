-- Core Reference Data for SkillGap Simulator (PostgreSQL / Supabase)

INSERT INTO job_roles (code, title, description, is_active)
SELECT 'JAVA_INTERN', 'Java Developer Intern',
       'Entry-level backend internship focused on core Java syntax, OOP design, SQL querying, and fundamental data structures.',
       TRUE
WHERE NOT EXISTS (SELECT 1 FROM job_roles WHERE code = 'JAVA_INTERN');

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

INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2
FROM job_roles r, skills s
WHERE r.code = 'JAVA_INTERN' AND s.code = 'JAVA_FUNDAMENTALS'
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2
FROM job_roles r, skills s
WHERE r.code = 'JAVA_INTERN' AND s.code = 'OOP'
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2
FROM job_roles r, skills s
WHERE r.code = 'JAVA_INTERN' AND s.code = 'SQL'
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

INSERT INTO role_skills (role_id, skill_id, weight_percent, demonstrated_threshold, min_questions)
SELECT r.id, s.id, 25.00, 75.00, 2
FROM job_roles r, skills s
WHERE r.code = 'JAVA_INTERN' AND s.code = 'DATA_STRUCTURES'
  AND NOT EXISTS (SELECT 1 FROM role_skills rs WHERE rs.role_id = r.id AND rs.skill_id = s.id);

