package com.skillgap.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.evaluation.EvaluationEngine;
import com.skillgap.evaluation.SqlSandboxService;
import com.skillgap.exception.ApiException;
import com.skillgap.model.JobRole;
import com.skillgap.model.Question;
import com.skillgap.model.RoleSkill;
import com.skillgap.model.Skill;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionSourceType;
import com.skillgap.model.enums.QuestionType;
import com.skillgap.model.enums.SkillCategory;
import com.skillgap.repository.JobRoleRepository;
import com.skillgap.repository.QuestionRepository;
import com.skillgap.repository.RoleSkillRepository;
import com.skillgap.service.RoleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Generates and resolves role-specific, skill-aligned practical assessment tasks
 * using structured AI generation with deterministic validation and fallback.
 */
@Service
public class AssessmentGenerationService {

    private static final Logger log = LoggerFactory.getLogger(AssessmentGenerationService.class);
    private static final String JAVA_INTERN_CODE = "JAVA_INTERN";

    private final AiRoleAnalysisClient aiClient;
    private final QuestionGenerationValidator validator;
    private final EvaluationEngine evaluationEngine;
    private final SqlSandboxService sqlSandboxService;
    private final JobRoleRepository jobRoleRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final QuestionRepository questionRepository;
    private final RoleService roleService;
    private final ObjectMapper objectMapper;

    private final int defaultTasksPerSkill;
    private final int minTasksPerSkill;
    private final int maxTasksPerSkill;
    private final String defaultDifficulty;
    private final int maxRetries;

    public AssessmentGenerationService(
            AiRoleAnalysisClient aiClient,
            QuestionGenerationValidator validator,
            EvaluationEngine evaluationEngine,
            SqlSandboxService sqlSandboxService,
            JobRoleRepository jobRoleRepository,
            RoleSkillRepository roleSkillRepository,
            QuestionRepository questionRepository,
            RoleService roleService,
            ObjectMapper objectMapper,
            @Value("${app.ai.assessment.tasks-per-skill:3}") int defaultTasksPerSkill,
            @Value("${app.ai.assessment.min-tasks-per-skill:2}") int minTasksPerSkill,
            @Value("${app.ai.assessment.max-tasks-per-skill:3}") int maxTasksPerSkill,
            @Value("${app.ai.assessment.default-difficulty:INTERMEDIATE}") String defaultDifficulty,
            @Value("${app.ai.max-retries:2}") int maxRetries) {
        this.aiClient = aiClient;
        this.validator = validator;
        this.evaluationEngine = evaluationEngine;
        this.sqlSandboxService = sqlSandboxService;
        this.jobRoleRepository = jobRoleRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.questionRepository = questionRepository;
        this.roleService = roleService;
        this.objectMapper = objectMapper;
        this.defaultTasksPerSkill = defaultTasksPerSkill;
        this.minTasksPerSkill = minTasksPerSkill;
        this.maxTasksPerSkill = maxTasksPerSkill;
        this.defaultDifficulty = defaultDifficulty;
        this.maxRetries = maxRetries;
    }

    @Transactional(readOnly = true)
    public AssessmentDtos.AssessmentStatusResponse getAssessmentStatus(Long roleId, Long userId) {
        JobRole role = jobRoleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));
        roleService.assertRoleAccessible(role, userId);

        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(roleId);
        return buildStatusResponse(role, roleSkills, defaultTasksPerSkill, null);
    }

    @Transactional
    public AssessmentDtos.AssessmentStatusResponse generateAssessmentForRole(
            Long roleId,
            Long userId,
            AssessmentDtos.GenerateAssessmentRequest request) {
        JobRole role = jobRoleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));
        roleService.assertRoleAccessible(role, userId);

        if (!role.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected role is not active.");
        }

        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(roleId);
        if (roleSkills.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Role '" + role.getTitle() + "' has no mapped skills yet. Analyze or add skills first.");
        }

        Difficulty requestedDifficulty = resolveDifficulty(request != null ? request.difficulty() : null);
        int tasksPerSkill = resolveTasksPerSkill(request != null ? request.tasksPerSkill() : null);
        boolean missingOnly = request == null || request.regenerateMissingOnly() == null || request.regenerateMissingOnly();

        // Preserve the classic Java Developer Intern assessment bank intact
        if (JAVA_INTERN_CODE.equalsIgnoreCase(role.getCode())) {
            return buildStatusResponse(role, roleSkills, defaultTasksPerSkill,
                    "Java Developer Intern preserves its curated 12-task practical assessment bank.");
        }

        int aiCreatedCount = 0;
        int fallbackCreatedCount = 0;

        for (RoleSkill rs : roleSkills) {
            Skill skill = rs.getSkill();
            List<Question> current = missingOnly
                    ? resolveQuestionsForRoleSkill(roleId, rs, tasksPerSkill)
                    : List.of();

            int needed = missingOnly
                    ? Math.max(0, tasksPerSkill - current.size())
                    : tasksPerSkill;

            if (needed == 0) {
                continue;
            }

            List<QuestionType> allowedTypes = selectTaskTypesForSkill(skill);
            List<String> existingTitles = collectExistingTitlesForSkill(skill.getId(), current);

            GenerationBatchResult batch = tryGenerateViaAi(role, skill, allowedTypes, requestedDifficulty, needed, existingTitles);
            if (!batch.questions().isEmpty()) {
                persistValidatedQuestions(role, skill, batch.questions(), QuestionSourceType.AI_GENERATED);
                aiCreatedCount += batch.questions().size();
            }

            int remaining = needed - batch.questions().size();
            if (remaining > 0) {
                List<QuestionGenerationValidator.ValidatedQuestion> fallbackItems =
                        buildDeterministicFallback(role, skill, allowedTypes, requestedDifficulty, remaining);
                persistValidatedQuestions(role, skill, fallbackItems, QuestionSourceType.SEEDED);
                fallbackCreatedCount += fallbackItems.size();
            }
        }

        String statusMsg;
        if (aiCreatedCount > 0 && fallbackCreatedCount == 0) {
            statusMsg = "Generated " + aiCreatedCount + " role-specific AI assessment task(s) at "
                    + requestedDifficulty.getDisplayLabel() + " difficulty.";
        } else if (aiCreatedCount > 0) {
            statusMsg = "Generated " + aiCreatedCount + " AI task(s) and " + fallbackCreatedCount
                    + " structured fallback task(s) for remaining skills.";
        } else if (fallbackCreatedCount > 0) {
            statusMsg = "Generated " + fallbackCreatedCount + " deterministic role-specific task(s) ("
                    + (aiClient.isConfigured() ? "AI response unavailable; used validated fallback" : "AI key not configured") + ").";
        } else {
            statusMsg = "Assessment already meets the " + tasksPerSkill + "-task-per-skill target.";
        }

        return buildStatusResponse(role, roleSkills, tasksPerSkill, statusMsg);
    }

    /**
     * Resolves the ordered list of assessment questions for a role without leaking unmapped skills.
     * Prefers role-specific questions first, followed by reusable shared/seeded questions for the skill.
     */
    @Transactional(readOnly = true)
    public List<Question> resolveAssessmentQuestions(Long roleId) {
        List<RoleSkill> roleSkills = roleSkillRepository.findByRoleIdOrderByIdAsc(roleId);
        List<Question> ordered = new ArrayList<>();
        Set<Long> seenQuestionIds = new LinkedHashSet<>();

        for (RoleSkill rs : roleSkills) {
            int cap = Math.max(defaultTasksPerSkill, rs.getMinQuestions());
            List<Question> forSkill = resolveQuestionsForRoleSkill(roleId, rs, cap);
            for (Question q : forSkill) {
                if (seenQuestionIds.add(q.getId())) {
                    ordered.add(q);
                }
            }
        }
        return ordered;
    }

    public List<Question> resolveQuestionsForRoleSkill(Long roleId, RoleSkill roleSkill, int cap) {
        Long skillId = roleSkill.getSkill().getId();
        List<Question> roleSpecific = questionRepository.findBySkillIdAndRoleIdAndPracticeOnlyFalseOrderByIdAsc(skillId, roleId);
        List<Question> shared = questionRepository.findBySkillIdAndRoleIdIsNullAndPracticeOnlyFalseOrderByIdAsc(skillId);

        List<Question> combined = new ArrayList<>();
        Set<Long> seenIds = new LinkedHashSet<>();
        for (Question q : roleSpecific) {
            if (combined.size() >= cap) {
                break;
            }
            if (seenIds.add(q.getId())) {
                combined.add(q);
            }
        }
        for (Question q : shared) {
            if (combined.size() >= cap) {
                break;
            }
            if (seenIds.add(q.getId())) {
                combined.add(q);
            }
        }
        return combined;
    }

    /**
     * Picks evaluator task types that fit the practical nature of the target skill.
     */
    public List<QuestionType> selectTaskTypesForSkill(Skill skill) {
        String hay = (safeLower(skill.getCode()) + " " + safeLower(skill.getName()) + " " + safeLower(skill.getDescription()));
        if (containsAny(hay, "sql", "database", "query", "postgres", "mysql", "relational", "rdbms")) {
            return List.of(QuestionType.SQL_TASK, QuestionType.CONCEPT_CHECK, QuestionType.DEBUGGING);
        }
        if (containsAny(hay, "docker", "kubernetes", "cloud", "aws", "azure", "gcp", "terraform",
                "devops", "ci/cd", "linux", "bash", "shell", "security", "iam", "network",
                "monitoring", "config", "git", "deployment", "helm", "nginx", "firewall")) {
            return List.of(QuestionType.CONFIG_COMMAND_TASK, QuestionType.SCENARIO_TASK, QuestionType.CONCEPT_CHECK, QuestionType.DEBUGGING);
        }
        if (containsAny(hay, "java", "python", "javascript", "typescript", "coding", "algorithm",
                "data structure", "oop", "spring", "react", "api", "rest", "backend", "frontend",
                "programming", "microservices", "pandas", "numpy", "pytorch", "scikit", "testing", "automation")) {
            return List.of(QuestionType.CODING_TASK, QuestionType.DEBUGGING, QuestionType.CONCEPT_CHECK, QuestionType.SCENARIO_TASK);
        }
        if (skill.getCategory() == SkillCategory.FOUNDATIONAL || skill.getCategory() == SkillCategory.SUPPORTING) {
            return List.of(QuestionType.SCENARIO_TASK, QuestionType.CONCEPT_CHECK, QuestionType.CONFIG_COMMAND_TASK);
        }
        return List.of(QuestionType.SCENARIO_TASK, QuestionType.CONCEPT_CHECK, QuestionType.CODING_TASK);
    }

    private GenerationBatchResult tryGenerateViaAi(JobRole role,
                                                   Skill skill,
                                                   List<QuestionType> allowedTypes,
                                                   Difficulty difficulty,
                                                   int count,
                                                   List<String> existingTitles) {
        if (!aiClient.isConfigured()) {
            return new GenerationBatchResult(List.of(), false);
        }

        String systemPrompt = buildSystemPrompt();
        String userPrompt = buildUserPrompt(role, skill, allowedTypes, difficulty, count, existingTitles);

        int attempts = Math.max(1, maxRetries + 1);
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                String rawJson = aiClient.requestStructuredJson(systemPrompt, userPrompt);
                List<QuestionGenerationValidator.ValidatedQuestion> validated =
                        validator.parseAndValidate(rawJson, skill, allowedTypes, difficulty, count);
                return new GenerationBatchResult(validated, true);
            } catch (Exception ex) {
                log.warn("AI question generation attempt {}/{} failed for role='{}', skill='{}': {}",
                        attempt, attempts, role.getTitle(), skill.getName(), ex.getMessage());
            }
        }
        return new GenerationBatchResult(List.of(), false);
    }

    private void persistValidatedQuestions(JobRole role,
                                             Skill skill,
                                             List<QuestionGenerationValidator.ValidatedQuestion> items,
                                             QuestionSourceType sourceType) {
        for (QuestionGenerationValidator.ValidatedQuestion item : items) {
            if (questionRepository.existsBySkillIdAndNormalizedTitle(skill.getId(), item.normalizedTitle())) {
                continue;
            }
            Question q = new Question();
            q.setSkill(skill);
            q.setRole(role);
            q.setTitle(item.title());
            q.setNormalizedTitle(item.normalizedTitle());
            q.setPrompt(item.prompt());
            q.setInstructions(item.instructions());
            q.setHints(item.hints());
            q.setQuestionType(item.questionType());
            q.setDifficulty(item.difficulty());
            q.setSourceType(sourceType);
            q.setStarterCode(item.starterCode());
            q.setEvaluationConfigJson(item.evaluationConfigJson());
            q.setMaxScore(item.maxScore());
            q.setPracticeOnly(false);
            q.setExplanation(item.explanation());
            questionRepository.save(q);
        }
    }

    private AssessmentDtos.AssessmentStatusResponse buildStatusResponse(JobRole role,
                                                                        List<RoleSkill> roleSkills,
                                                                        int targetPerSkill,
                                                                        String overrideMessage) {
        List<AssessmentDtos.SkillQuestionSummary> summaries = new ArrayList<>();
        int totalQuestions = 0;
        int requiredQuestions = 0;
        int missingQuestions = 0;
        boolean allReady = !roleSkills.isEmpty();

        boolean sawAi = false;
        boolean sawSeeded = false;

        for (RoleSkill rs : roleSkills) {
            int requiredForSkill = Math.max(minTasksPerSkill, Math.min(rs.getMinQuestions(), targetPerSkill));
            List<Question> resolved = resolveQuestionsForRoleSkill(role.getId(), rs, Math.max(targetPerSkill, requiredForSkill));
            int count = resolved.size();
            boolean skillReady = count >= requiredForSkill;

            if (!skillReady) {
                allReady = false;
            }
            totalQuestions += count;
            requiredQuestions += requiredForSkill;
            missingQuestions += Math.max(0, requiredForSkill - count);

            List<QuestionType> types = new ArrayList<>();
            for (Question q : resolved) {
                if (!types.contains(q.getQuestionType())) {
                    types.add(q.getQuestionType());
                }
                if (q.getSourceType() == QuestionSourceType.AI_GENERATED) {
                    sawAi = true;
                } else {
                    sawSeeded = true;
                }
            }

            summaries.add(new AssessmentDtos.SkillQuestionSummary(
                    rs.getSkill().getId(),
                    rs.getSkill().getCode(),
                    rs.getSkill().getName(),
                    rs.getSkill().getCategory() != null ? rs.getSkill().getCategory().name() : "TECHNICAL",
                    count,
                    requiredForSkill,
                    skillReady,
                    types
            ));
        }

        String generationSource = !sawAi && !sawSeeded ? "NONE"
                : sawAi && sawSeeded ? "HYBRID"
                : sawAi ? "AI"
                : "SEEDED";

        String message = overrideMessage != null ? overrideMessage
                : allReady
                ? "Assessment ready (" + totalQuestions + " practical tasks across " + roleSkills.size() + " skills)."
                : "Assessment incomplete: " + missingQuestions + " more task(s) needed across mapped skills.";

        return new AssessmentDtos.AssessmentStatusResponse(
                role.getId(),
                role.getCode(),
                role.getTitle(),
                allReady && totalQuestions > 0,
                totalQuestions,
                requiredQuestions,
                missingQuestions,
                summaries,
                message,
                generationSource,
                aiClient.isConfigured() ? aiClient.getProviderName() : "deterministic-fallback",
                aiClient.isConfigured() ? aiClient.getModelName() : "rule-engine"
        );
    }

    private List<QuestionGenerationValidator.ValidatedQuestion> buildDeterministicFallback(
            JobRole role,
            Skill skill,
            List<QuestionType> allowedTypes,
            Difficulty difficulty,
            int count) {
        List<QuestionGenerationValidator.ValidatedQuestion> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            QuestionType chosenType = allowedTypes.get(i % allowedTypes.size());
            QuestionGenerationValidator.ValidatedQuestion candidate = createFallbackTask(role, skill, chosenType, difficulty, i + 1);
            evaluationEngine.validateQuestionConfig(candidate.questionType(), candidate.evaluationConfigJson());
            result.add(candidate);
        }
        return result;
    }

    private QuestionGenerationValidator.ValidatedQuestion createFallbackTask(
            JobRole role,
            Skill skill,
            QuestionType type,
            Difficulty difficulty,
            int index) {
        String diffLabel = difficulty.getDisplayLabel();
        String skillName = skill.getName();
        String roleTitle = role.getTitle();

        return switch (type) {
            case SQL_TASK -> buildFallbackSqlTask(roleTitle, skill, difficulty, index);
            case DEBUGGING -> buildFallbackDebuggingTask(roleTitle, skill, difficulty, index);
            case CODING_TASK -> buildFallbackCodingTask(roleTitle, skill, difficulty, index);
            case CONFIG_COMMAND_TASK -> buildFallbackConfigCommandTask(roleTitle, skill, difficulty, index);
            case SCENARIO_TASK -> buildFallbackScenarioTask(roleTitle, skill, difficulty, index);
            case CONCEPT_CHECK -> buildFallbackConceptCheckTask(roleTitle, skill, difficulty, diffLabel, index);
        };
    }

    private QuestionGenerationValidator.ValidatedQuestion buildFallbackSqlTask(
            String roleTitle, Skill skill, Difficulty difficulty, int index) {
        String baseTitle = skill.getName() + " Query Task (" + difficulty.getDisplayLabel() + " #" + index + ")";
        String title = resolveUniqueTitle(skill.getId(), baseTitle);

        String prompt;
        String expectedSql;
        String starterCode;
        String explanation;

        if (difficulty == Difficulty.BEGINNER || difficulty == Difficulty.EASY) {
            prompt = "As a " + roleTitle + ", query the `employees` table in the SQL sandbox to return each employee's `name` and `salary` where `salary >= 75000`, ordered by `salary` descending.";
            expectedSql = "SELECT name, salary FROM employees WHERE salary >= 75000 ORDER BY salary DESC";
            starterCode = "SELECT name, salary\nFROM employees\nWHERE ...\nORDER BY ...;";
            explanation = "Filter numeric columns using WHERE before sorting results descending with ORDER BY salary DESC.";
        } else if (difficulty == Difficulty.ADVANCED || difficulty == Difficulty.HARD) {
            prompt = "As a " + roleTitle + ", join `departments` and `employees` to report each department's `name` as `department_name` and total `salary` as `total_payroll` for departments with total payroll above 150000, ordered by `total_payroll` descending.";
            expectedSql = "SELECT d.name AS department_name, SUM(e.salary) AS total_payroll FROM departments d JOIN employees e ON d.id = e.department_id GROUP BY d.name HAVING SUM(e.salary) > 150000 ORDER BY total_payroll DESC";
            starterCode = "SELECT d.name AS department_name, SUM(e.salary) AS total_payroll\nFROM departments d\nJOIN employees e ON ...\nGROUP BY ...\nHAVING ...\nORDER BY total_payroll DESC;";
            explanation = "JOIN relates departments to employees; GROUP BY aggregates salaries per department and HAVING filters aggregated totals.";
        } else {
            prompt = "As a " + roleTitle + ", join `departments` and `employees` to return each department's `name` and employee count (`employee_count`), ordered by `employee_count` descending and `name` ascending.";
            expectedSql = "SELECT d.name, COUNT(e.id) AS employee_count FROM departments d LEFT JOIN employees e ON d.id = e.department_id GROUP BY d.name ORDER BY employee_count DESC, d.name ASC";
            starterCode = "SELECT d.name, COUNT(e.id) AS employee_count\nFROM departments d\nLEFT JOIN employees e ON d.id = e.department_id\nGROUP BY d.name\nORDER BY ...;";
            explanation = "LEFT JOIN preserves departments even if headcount is zero, and GROUP BY d.name computes per-department counts.";
        }

        String evalJson = serializeConfig(Map.of("expectedQuery", expectedSql, "ordered", true));
        return new QuestionGenerationValidator.ValidatedQuestion(
                title,
                RoleService.normalizeTitle(title),
                prompt,
                "Write a single read-only SELECT query matching exact column names, aliases, and sort order.",
                "Inspect the sandbox tables: departments(id, name, location), employees(id, name, department_id, salary, hire_year), projects(id, title, department_id, budget).",
                QuestionType.SQL_TASK,
                difficulty,
                starterCode,
                evalJson,
                BigDecimal.valueOf(10.00),
                explanation
        );
    }

    private QuestionGenerationValidator.ValidatedQuestion buildFallbackConceptCheckTask(
            String roleTitle, Skill skill, Difficulty difficulty, String diffLabel, int index) {
        String baseTitle = skill.getName() + " Core Principles (" + roleTitle + " #" + index + ")";
        String title = resolveUniqueTitle(skill.getId(), baseTitle);

        String prompt = "In the context of " + roleTitle + " work at " + diffLabel + " level, which practice best demonstrates strong command of " + skill.getName() + "?";
        List<Map<String, String>> options = List.of(
                Map.of("key", "A", "text", "Skipping validation, observability, and edge-case checks to ship changes faster"),
                Map.of("key", "B", "text", "Applying clear abstractions, measurable verification, and explicit failure handling aligned with " + skill.getName()),
                Map.of("key", "C", "text", "Hardcoding environment secrets and assumptions directly inside business components"),
                Map.of("key", "D", "text", "Duplicating unreviewed logic across modules instead of defining clean interfaces")
        );
        String evalJson = serializeConfig(Map.of("options", options, "correctOption", "B"));

        return new QuestionGenerationValidator.ValidatedQuestion(
                title,
                RoleService.normalizeTitle(title),
                prompt,
                "Select the single option (A, B, C, or D) that reflects industry best practices for " + skill.getName() + ".",
                "Look for maintainability, testability, security, and clear engineering trade-offs.",
                QuestionType.CONCEPT_CHECK,
                difficulty,
                "",
                evalJson,
                BigDecimal.valueOf(10.00),
                "Option B prioritizes clear structure, verification, and safe failure handling expected in production " + roleTitle + " systems."
        );
    }

    private QuestionGenerationValidator.ValidatedQuestion buildFallbackDebuggingTask(
            String roleTitle, Skill skill, Difficulty difficulty, int index) {
        String baseTitle = "Debug " + skill.getName() + " Reliability Defect (" + difficulty.getDisplayLabel() + " #" + index + ")";
        String title = resolveUniqueTitle(skill.getId(), baseTitle);

        String starter = """
                // Fix the defective handler below for %s:
                // Problems: swallows exceptions silently and skips null/empty input checks.
                function processTask(input) {
                    try {
                        return input.value.trim();
                    } catch (err) {
                        return null;
                    }
                }
                """.formatted(skill.getName());

        String prompt = "For a " + roleTitle + " module in " + skill.getName()
                + ", identify and fix two defects in the snippet: (1) missing guard check for null/empty `input` or `input.value`, and (2) silent exception swallowing (`catch` returning `null` without logging or throwing an explicit error).";

        String evalJson = serializeConfig(Map.of(
                "rules", List.of(
                        Map.of("description", "Add explicit guard check for null/missing input", "pattern", "(?i)(if\\s*\\(|==\\s*null|!\\s*input|Optional|requireNonNull|Objects\\.|blank|isEmpty|throw)", "weight", 5),
                        Map.of("description", "Replace silent catch with explicit error throw or logging", "pattern", "(?i)(throw\\s+new|throw\\s+|logger\\.|log\\.|console\\.error|IllegalArgumentException)", "weight", 5)
                ),
                "forbiddenPatterns", List.of("catch\\s*\\([^)]*\\)\\s*\\{\\s*return\\s+null\\s*;\\s*\\}")
        ));

        return new QuestionGenerationValidator.ValidatedQuestion(
                title,
                RoleService.normalizeTitle(title),
                prompt,
                "Edit the snippet to validate inputs upfront and propagate or log errors instead of returning null silently.",
                "Check edge cases first (guard clause) and never silence errors inside catch blocks.",
                QuestionType.DEBUGGING,
                difficulty,
                starter,
                evalJson,
                BigDecimal.valueOf(10.00),
                "Defensive guard clauses prevent downstream NullPointer/TypeError bugs, and explicit error propagation keeps failures observable."
        );
    }

    private QuestionGenerationValidator.ValidatedQuestion buildFallbackCodingTask(
            String roleTitle, Skill skill, Difficulty difficulty, int index) {
        String baseTitle = "Implement " + skill.getName() + " Service Guard (" + difficulty.getDisplayLabel() + " #" + index + ")";
        String title = resolveUniqueTitle(skill.getId(), baseTitle);

        boolean pythonFocus = skill.getName().toLowerCase(Locale.ROOT).contains("python")
                || roleTitle.toLowerCase(Locale.ROOT).contains("python")
                || roleTitle.toLowerCase(Locale.ROOT).contains("machine learning")
                || roleTitle.toLowerCase(Locale.ROOT).contains("data");

        String starter = pythonFocus
                ? "def summarize_metrics(records):\n    # TODO: filter valid numeric records, handle empty input, and return average score\n    pass\n"
                : "public double computeReadinessAverage(List<Double> scores) {\n    // TODO: validate input, guard empty list, and return average\n    return 0.0;\n}\n";

        String prompt = "As a " + roleTitle + " practicing " + skill.getName()
                + ", implement the function to validate non-empty numeric inputs, reject or skip invalid entries safely, iterate cleanly over the collection, and return the computed metric.";

        String pattern = pythonFocus
                ? "(?i)(if\\s+not\\s+|len\\(|raise\\s+|return\\s+0)"
                : "(?i)(if\\s*\\(|isEmpty|==\\s*null|throw\\s+new|return\\s+0)";

        String evalJson = serializeConfig(Map.of(
                "rubric", List.of(
                        Map.of("description", "Handle null or empty input safely", "requiredPatterns", List.of(pattern), "points", 4),
                        Map.of("description", "Iterate and aggregate values deterministically", "requiredPatterns", List.of("(?i)(for\\s+|while\\s+|stream\\(|sum\\()"), "points", 3),
                        Map.of("description", "Return computed average or throw explicit validation error", "requiredPatterns", List.of("(?i)(return\\s+)"), "points", 3)
                )
        ));

        return new QuestionGenerationValidator.ValidatedQuestion(
                title,
                RoleService.normalizeTitle(title),
                prompt,
                "Complete the starter function cleanly without modifying its public signature.",
                "Guard empty collections before dividing by count to avoid division-by-zero bugs.",
                QuestionType.CODING_TASK,
                difficulty,
                starter,
                evalJson,
                BigDecimal.valueOf(10.00),
                "Safe collection aggregation requires explicit empty checks before computing averages."
        );
    }

    private QuestionGenerationValidator.ValidatedQuestion buildFallbackConfigCommandTask(
            String roleTitle, Skill skill, Difficulty difficulty, int index) {
        String baseTitle = skill.getName() + " Practical Config Task (" + difficulty.getDisplayLabel() + " #" + index + ")";
        String title = resolveUniqueTitle(skill.getId(), baseTitle);

        String prompt = "For a " + roleTitle + " workflow involving " + skill.getName()
                + ", write a production-safe configuration or CLI specification that enforces: (1) non-root / least-privilege execution or read-only safety, (2) explicit health/verification check or timeout, and (3) environment-variable configuration rather than hardcoded secrets.";

        String starter = "# Provide your CLI command(s), Dockerfile, Kubernetes YAML, or IAM/CI config below:\n";
        String evalJson = serializeConfig(Map.of(
                "rules", List.of(
                        Map.of("description", "Include least-privilege, user isolation, or explicit permission scope", "pattern", "(?i)(USER\\s+|runAsNonRoot|chmod|role|policy|least|readOnly|--read-only|allow|deny|ssh)", "weight", 4),
                        Map.of("description", "Include verification, healthcheck, timeout, or dry-run flag", "pattern", "(?i)(HEALTHCHECK|livenessProbe|readinessProbe|timeout|--check|--dry-run|verify|test|status)", "weight", 3),
                        Map.of("description", "Reference environment variable or secret reference instead of inline credentials", "pattern", "(?i)(\\$\\{?[A-Z0-9_]+\\}?|ENV\\s+|secretKeyRef|envFrom|configMap)", "weight", 3)
                ),
                "forbiddenPatterns", List.of("(?i)(chmod\\s+777|password\\s*=\\s*['\"]?admin|--privileged\\s+true)")
        ));

        return new QuestionGenerationValidator.ValidatedQuestion(
                title,
                RoleService.normalizeTitle(title),
                prompt,
                "Provide valid CLI syntax or YAML/Dockerfile configuration following security and reliability controls.",
                "Include non-root/least-privilege scope, health verification or timeout, and ${ENV_VAR} injection (avoid chmod 777 or hardcoded passwords).",
                QuestionType.CONFIG_COMMAND_TASK,
                difficulty,
                starter,
                evalJson,
                BigDecimal.valueOf(10.00),
                "Production configs isolate privileges, verify readiness automatically, and externalize secrets via environment or secret references."
        );
    }

    private QuestionGenerationValidator.ValidatedQuestion buildFallbackScenarioTask(
            String roleTitle, Skill skill, Difficulty difficulty, int index) {
        String baseTitle = skill.getName() + " Engineering Scenario (" + difficulty.getDisplayLabel() + " #" + index + ")";
        String title = resolveUniqueTitle(skill.getId(), baseTitle);

        String prompt = "Scenario for " + roleTitle + ": A production workflow relying on " + skill.getName()
                + " degrades silently during peak traffic, causing stale outputs and cascading retries. "
                + "Explain (1) how you diagnose the root cause using telemetry/metrics or logs, "
                + "(2) what immediate mitigation & validation control you apply safely, and "
                + "(3) what long-term design safeguard prevents recurrence.";

        String evalJson = serializeConfig(Map.of(
                "minWords", 15,
                "rubric", List.of(
                        Map.of("description", "Diagnostic strategy using logs, metrics, tracing, or validation", "requiredPatterns", List.of("(?i)(log|metric|trace|monitor|inspect|profile|query|reproduce)"), "points", 4),
                        Map.of("description", "Safe mitigation such as timeout, rate limit, rollback, circuit breaker, or guard", "requiredPatterns", List.of("(?i)(timeout|rollback|limit|circuit|backoff|cache|isolate|validate|fallback)"), "points", 3),
                        Map.of("description", "Preventive testing, alert threshold, or automated check", "requiredPatterns", List.of("(?i)(alert|test|automate|ci|regression|sla|slo|monitor|guardrail)"), "points", 3)
                ),
                "forbiddenPatterns", List.of("(?i)(ignore the error|disable security|delete production)")
        ));

        return new QuestionGenerationValidator.ValidatedQuestion(
                title,
                RoleService.normalizeTitle(title),
                prompt,
                "Write a structured response covering root-cause diagnosis, safe mitigation, and long-term prevention.",
                "Be concrete about metrics/logs for diagnosis, safe containment (backoff/rollback/timeouts), and automated regression prevention.",
                QuestionType.SCENARIO_TASK,
                difficulty,
                "",
                evalJson,
                BigDecimal.valueOf(10.00),
                "Strong scenario engineering pairs observability-led diagnosis with bounded mitigations and automated preventive tests."
        );
    }

    private String resolveUniqueTitle(Long skillId, String baseTitle) {
        String candidate = baseTitle.length() > 180 ? baseTitle.substring(0, 180) : baseTitle;
        int suffix = 1;
        while (questionRepository.existsBySkillIdAndNormalizedTitle(skillId, RoleService.normalizeTitle(candidate))) {
            String tag = " (" + (++suffix) + ")";
            int limit = Math.min(baseTitle.length(), 180 - tag.length());
            candidate = baseTitle.substring(0, limit) + tag;
        }
        return candidate;
    }

    private String serializeConfig(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize fallback evaluation config.", ex);
        }
    }

    private List<String> collectExistingTitlesForSkill(Long skillId, List<Question> resolved) {
        Set<String> titles = new LinkedHashSet<>();
        for (Question q : resolved) {
            titles.add(q.getTitle());
        }
        for (Question q : questionRepository.findBySkillIdAndPracticeOnlyFalse(skillId)) {
            titles.add(q.getTitle());
        }
        return new ArrayList<>(titles);
    }

    private Difficulty resolveDifficulty(String raw) {
        try {
            return Difficulty.parseFlexible(raw == null || raw.isBlank() ? defaultDifficulty : raw);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private int resolveTasksPerSkill(Integer requested) {
        if (requested == null) {
            return defaultTasksPerSkill;
        }
        if (requested < minTasksPerSkill || requested > maxTasksPerSkill) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "tasksPerSkill must be between " + minTasksPerSkill + " and " + maxTasksPerSkill + ".");
        }
        return requested;
    }

    private String buildSystemPrompt() {
        return """
                You are an expert technical assessment designer. Output strictly valid JSON (no markdown commentary) containing a top-level "questions" array.
                Each object in "questions" MUST have:
                - "title": concise unique task title (<= 140 chars)
                - "prompt": clear realistic problem statement tailored to the target role and difficulty
                - "instructions": concise step-by-step instructions on expected answer format
                - "hints": optional helpful hint (1-2 sentences) without giving away the answer
                - "questionType": one of the allowed types listed in the user prompt
                - "difficulty": "BEGINNER", "INTERMEDIATE", or "ADVANCED"
                - "starterCode": optional starter snippet (empty string "" if not needed)
                - "maxScore": 10
                - "explanation": concise answer rationale (1-3 sentences)
                - "evaluationConfig": valid JSON config matching questionType:
                  1) CONCEPT_CHECK: {"options":[{"key":"A","text":"..."},{"key":"B","text":"..."},{"key":"C","text":"..."},{"key":"D","text":"..."}],"correctOption":"B"}
                  2) DEBUGGING: {"rules":[{"description":"...","pattern":"java_or_generic_regex","weight":5}],"forbiddenPatterns":["regex_of_bug"]}
                  3) CODING_TASK: {"rubric":[{"description":"...","requiredPatterns":["regex"],"points":5}]}
                  4) SQL_TASK: {"expectedQuery":"SELECT ...","ordered":true} (ONLY single read-only SELECT query on provided sandbox tables)
                  5) SCENARIO_TASK: {"minWords":15,"rubric":[{"description":"...","requiredPatterns":["regex"],"points":5}],"forbiddenPatterns":["regex"]}
                  6) CONFIG_COMMAND_TASK: {"rules":[{"description":"...","pattern":"regex","weight":5}],"forbiddenPatterns":["regex"]}
                All regex patterns MUST be valid Java Pattern regexes and should be practical (not overly brittle).
                """;
    }

    private String buildUserPrompt(JobRole role,
                                   Skill skill,
                                   List<QuestionType> allowedTypes,
                                   Difficulty difficulty,
                                   int count,
                                   List<String> existingTitles) {
        StringBuilder sb = new StringBuilder();
        sb.append("Generate exactly ").append(count).append(" unique practical assessment task(s) for:\n");
        sb.append("- Target Role: ").append(role.getTitle()).append(" (").append(role.getDescription()).append(")\n");
        sb.append("- Skill: ").append(skill.getName()).append(" (Category: ").append(skill.getCategory()).append(")\n");
        sb.append("- Skill Description: ").append(skill.getDescription()).append("\n");
        sb.append("- Difficulty: ").append(difficulty.name()).append(" (").append(difficulty.getDisplayLabel()).append(")\n");
        sb.append("- Allowed questionType values ONLY: ").append(allowedTypes).append("\n");
        sb.append("- Choose diverse types from the allowed list matching the nature of the skill.\n");

        if (allowedTypes.contains(QuestionType.SQL_TASK)) {
            sb.append("- SQL Sandbox Tables (use exact lowercase names if creating SQL_TASK): ")
                    .append(sqlSandboxService.getSchemaSummary()).append("\n");
        }
        if (!existingTitles.isEmpty()) {
            sb.append("- Avoid duplicating existing titles: ").append(existingTitles).append("\n");
        }
        return sb.toString();
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private String safeLower(String val) {
        return val == null ? "" : val.toLowerCase(Locale.ROOT);
    }

    private record GenerationBatchResult(
            List<QuestionGenerationValidator.ValidatedQuestion> questions,
            boolean usedAi
    ) {}
}
