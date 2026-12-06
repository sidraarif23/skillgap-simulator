package com.skillgap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.ai.AssessmentGenerationService;
import com.skillgap.ai.RoadmapGenerationValidator;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.RoadmapDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.Skill;
import com.skillgap.model.enums.*;
import com.skillgap.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class LearningRoadmapTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private AssessmentService assessmentService;

    @Autowired
    private AssessmentGenerationService assessmentGenerationService;

    @Autowired
    private LearningRoadmapService roadmapService;

    @Autowired
    private RoadmapGenerationValidator roadmapValidator;

    @Autowired
    private SkillRepository skillRepository;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    private String tokenA;
    private Long userAId;
    private String tokenB;

    @BeforeEach
    void setupUsers() {
        when(aiClient.isConfigured()).thenReturn(false);

        String emailA = "roadmap.a." + UUID.randomUUID().toString().substring(0, 8) + "@skillgap.edu";
        AuthDtos.AuthResponse authA = authService.register(
                new AuthDtos.RegisterRequest("Roadmap Learner A", emailA, "password123", UserRole.STUDENT));
        this.tokenA = authA.token();
        this.userAId = authA.user().id();

        String emailB = "roadmap.b." + UUID.randomUUID().toString().substring(0, 8) + "@skillgap.edu";
        AuthDtos.AuthResponse authB = authService.register(
                new AuthDtos.RegisterRequest("Roadmap Learner B", emailB, "password123", UserRole.STUDENT));
        this.tokenB = authB.token();
    }

    @Test
    void mixedProficiencyRoadmapClassifiesWeakUntestedStrongAndEnforcesCompletionRequirements() throws Exception {
        RoleDtos.JobRoleDto javaIntern = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow();

        // Attempt 1:
        // - SQL -> DEMONSTRATED (LOW priority)
        // - JAVA_FUNDAMENTALS -> NEEDS_IMPROVEMENT (HIGH priority)
        // - OOP & DATA_STRUCTURES -> UNTESTED (MEDIUM priority, never treated as failed)
        AssessmentDtos.AttemptDetailResponse attempt = assessmentService.startAttempt(userAId, javaIntern.id());
        for (AssessmentDtos.QuestionView q : attempt.questions()) {
            switch (q.title()) {
                case "High-Earning Employees Query" -> assessmentService.submitAnswer(userAId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(),
                                "SELECT name, salary FROM employees WHERE salary > 60000 ORDER BY salary DESC"));
                case "Department Average Salary Aggregation" -> assessmentService.submitAnswer(userAId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(),
                                "SELECT d.name AS department_name, AVG(e.salary) AS avg_salary FROM departments d JOIN employees e ON d.id = e.department_id GROUP BY d.id, d.name ORDER BY d.name ASC"));
                case "WHERE vs HAVING in SQL" -> assessmentService.submitAnswer(userAId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
                case "String Pool & Reference Equality" -> assessmentService.submitAnswer(userAId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "D")); // Wrong -> NEEDS_IMPROVEMENT
                default -> {
                    // Leave OOP & Data Structures skipped -> UNTESTED
                }
            }
        }
        assessmentService.completeAttempt(userAId, attempt.attemptId());

        // Roadmap auto-created on completeAttempt and accessible via API
        RoadmapDtos.LearningRoadmapResponse roadmap = roadmapService.getRoadmapForAttempt(userAId, attempt.attemptId());
        assertEquals(4, roadmap.totalModules());
        assertEquals(1, roadmap.highPriorityCount());
        assertEquals(2, roadmap.mediumPriorityCount());
        assertEquals(1, roadmap.lowPriorityCount());
        assertEquals(0, roadmap.completedModules());

        RoadmapDtos.RoadmapModuleDto javaMod = roadmap.modules().stream()
                .filter(m -> "JAVA_FUNDAMENTALS".equals(m.skillCode()))
                .findFirst().orElseThrow();
        assertEquals(ModulePriority.HIGH, javaMod.priority());
        assertEquals(ProficiencyStatus.NEEDS_IMPROVEMENT, javaMod.proficiencyStatus());
        assertFalse(javaMod.learningObjectives().isEmpty());
        assertFalse(javaMod.learningTopics().isEmpty());
        assertFalse(javaMod.resources().isEmpty());
        assertFalse(javaMod.practiceExercises().isEmpty());
        assertFalse(javaMod.practicalAssignment().isBlank());
        assertEquals(4, javaMod.completionCriteria().size());

        // Untested skills MUST stay UNTESTED (not failed) and MEDIUM priority
        RoadmapDtos.RoadmapModuleDto dsMod = roadmap.modules().stream()
                .filter(m -> "DATA_STRUCTURES".equals(m.skillCode()))
                .findFirst().orElseThrow();
        assertEquals(ProficiencyStatus.UNTESTED, dsMod.proficiencyStatus());
        assertEquals(ModulePriority.MEDIUM, dsMod.priority());
        assertTrue(dsMod.skippedTasksCount() > 0);
        assertEquals("JAVA_FUNDAMENTALS", javaMod.skillCode());
        // Incomplete prerequisite Java Fundamentals must precede OOP & Data Structures
        assertTrue(javaMod.moduleOrder() < dsMod.moduleOrder());

        RoadmapDtos.RoadmapModuleDto sqlMod = roadmap.modules().stream()
                .filter(m -> "SQL".equals(m.skillCode()))
                .findFirst().orElseThrow();
        assertEquals(ProficiencyStatus.DEMONSTRATED, sqlMod.proficiencyStatus());
        assertEquals(ModulePriority.LOW, sqlMod.priority());
        assertEquals(Difficulty.ADVANCED, sqlMod.difficulty());

        // Security: User B cannot access User A's roadmap
        mockMvc.perform(get("/api/roadmaps/" + roadmap.id())
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Opening/starting a module moves it to IN_PROGRESS, NEVER COMPLETED
        RoadmapDtos.LearningRoadmapResponse afterStart = roadmapService.startModule(userAId, javaMod.id());
        assertEquals(1, afterStart.startedModules());
        assertEquals(0, afterStart.completedModules());
        RoadmapDtos.RoadmapModuleDto startedJavaMod = afterStart.modules().stream()
                .filter(m -> m.id().equals(javaMod.id())).findFirst().orElseThrow();
        assertEquals(ModuleStatus.IN_PROGRESS, startedJavaMod.status());
        assertNotNull(startedJavaMod.startedAt());

        // Verify enriched learning resources exist (written explanation, concept summary, code example, trusted verified docs)
        assertTrue(startedJavaMod.resources().stream().anyMatch(r -> r.resourceType() == ResourceType.WRITTEN_EXPLANATION && r.contentBody() != null));
        assertTrue(startedJavaMod.resources().stream().anyMatch(r -> r.resourceType() == ResourceType.CONCEPT_SUMMARY && r.contentBody() != null));
        assertTrue(startedJavaMod.resources().stream().anyMatch(r -> r.resourceType() == ResourceType.CODE_EXAMPLE && r.contentBody() != null));
        assertTrue(startedJavaMod.resources().stream().anyMatch(r -> r.url() != null && !r.url().isBlank() && r.urlVerified()));

        // Completion Gate 1: Reject completing dsMod while prerequisite javaMod is incomplete
        roadmapService.updateModuleChecklist(userAId, dsMod.id(), new RoadmapDtos.UpdateModuleChecklistRequest(
                dsMod.completionCriteria().stream().map(RoadmapDtos.CompletionCriterionDto::key).toList(),
                "Built and tested custom stack and queue implementations."
        ));
        assertThrows(ApiException.class, () ->
                roadmapService.completeModule(userAId, dsMod.id(), null));

        // Completion Gate 2: Reject completing javaMod when exercises & mini-project haven't been passed
        List<String> javaKeys = startedJavaMod.completionCriteria().stream()
                .map(RoadmapDtos.CompletionCriterionDto::key).toList();
        roadmapService.updateModuleChecklist(userAId, javaMod.id(),
                new RoadmapDtos.UpdateModuleChecklistRequest(javaKeys, "Fixed Wrapper equality and verified with 3 unit tests."));
        assertThrows(ApiException.class, () ->
                roadmapService.completeModule(userAId, javaMod.id(), null));

        // Study all resources + complete interactive exercises + complete mini-project on javaMod
        for (RoadmapDtos.LearningResourceDto res : startedJavaMod.resources()) {
            roadmapService.markResourceStudied(userAId, javaMod.id(), res.id(),
                    new RoadmapDtos.MarkResourceStudiedRequest(true, 45));
        }
        RoadmapDtos.LearningRoadmapResponse afterExercises = solveModuleExercises(startedJavaMod);
        assertTrue(afterExercises.completedExercisesCount() >= startedJavaMod.totalExercisesCount());
        assertTrue(afterExercises.averagePracticeScorePercent().compareTo(BigDecimal.valueOf(60)) >= 0);
        assertTrue(afterExercises.totalTimeSpentSeconds() > 0);

        // Fail mini-project first when too brief, then submit substantive solution
        if (startedJavaMod.miniProject() != null) {
            RoadmapDtos.LearningRoadmapResponse briefProj = roadmapService.submitMiniProject(
                    userAId, startedJavaMod.miniProject().id(),
                    new RoadmapDtos.SubmitMiniProjectRequest("too short", null, 30));
            RoadmapDtos.RoadmapModuleDto brieflySubmitted = briefProj.modules().stream()
                    .filter(m -> m.id().equals(javaMod.id())).findFirst().orElseThrow();
            assertFalse(brieflySubmitted.miniProject().passed());
            assertThrows(ApiException.class, () -> roadmapService.completeModule(userAId, javaMod.id(), null));

            RoadmapDtos.LearningRoadmapResponse passedProj = roadmapService.submitMiniProject(
                    userAId, startedJavaMod.miniProject().id(),
                    new RoadmapDtos.SubmitMiniProjectRequest(
                            "public interface NotificationChannel { void send(String msg); } public class EmailChannel implements NotificationChannel { private final String from; public EmailChannel(String f){ this.from = java.util.Objects.requireNonNull(f); } @Override public void send(String msg){ if(msg==null) throw new IllegalArgumentException(); } } Verified with unit test assert calls.",
                            "https://github.com/example-student/java-oop-mini",
                            180));
            RoadmapDtos.RoadmapModuleDto passedProjMod = passedProj.modules().stream()
                    .filter(m -> m.id().equals(javaMod.id())).findFirst().orElseThrow();
            assertTrue(passedProjMod.miniProject().passed());
            assertTrue(passedProj.submittedProjectsCount() >= 1);
        }

        // Now completeModule succeeds and unlocks dependent dsMod
        RoadmapDtos.LearningRoadmapResponse afterJavaDone = roadmapService.completeModule(
                userAId, javaMod.id(),
                new RoadmapDtos.CompleteModuleRequest("Completed all Java lessons, exercises, and notification engine mini-project."));
        assertEquals(1, afterJavaDone.completedModules());
        assertEquals(25, afterJavaDone.overallProgressPercent());

        RoadmapDtos.RoadmapModuleDto refreshedDs = afterJavaDone.modules().stream()
                .filter(m -> m.id().equals(dsMod.id())).findFirst().orElseThrow();
        assertTrue(refreshedDs.prerequisitesSatisfied());

        // Solve dsMod exercises & mini-project and complete dsMod via REST endpoint
        for (RoadmapDtos.LearningResourceDto res : refreshedDs.resources()) {
            roadmapService.markResourceStudied(userAId, refreshedDs.id(), res.id(),
                    new RoadmapDtos.MarkResourceStudiedRequest(true, 30));
        }
        solveModuleExercises(refreshedDs);
        if (refreshedDs.miniProject() != null) {
            roadmapService.submitMiniProject(userAId, refreshedDs.miniProject().id(),
                    new RoadmapDtos.SubmitMiniProjectRequest(
                            "Implemented validated Stack and Queue service with null guard exception checks, interface contract design, and 3 assert unit test cases verifying empty-pop edge output.",
                            null, 150));
        }

        mockMvc.perform(post("/api/roadmaps/modules/" + refreshedDs.id() + "/complete")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignmentNotes\":\"Completed Data Structures drills and mini-project successfully.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedModules", is(2)))
                .andExpect(jsonPath("$.overallProgressPercent", is(50)));
    }

    @Test
    void dependencyOrderingRespectsPythonAndStatsBeforeMlAndUpdatesAcrossMultipleAttempts() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 5);
        RoleDtos.AnalyzedSkillItem pythonSpec = new RoleDtos.AnalyzedSkillItem(
                "Python Programming " + suffix, SkillCategory.TECHNICAL,
                "Core Python data structures and functions", BigDecimal.valueOf(30),
                SkillImportance.HIGH, "Required foundation"
        );
        RoleDtos.AnalyzedSkillItem statsSpec = new RoleDtos.AnalyzedSkillItem(
                "Statistics " + suffix, SkillCategory.FOUNDATIONAL,
                "Probability distributions and hypothesis testing", BigDecimal.valueOf(30),
                SkillImportance.HIGH, "Mathematical foundation for ML"
        );
        RoleDtos.AnalyzedSkillItem mlSpec = new RoleDtos.AnalyzedSkillItem(
                "Machine Learning Algorithms " + suffix, SkillCategory.TECHNICAL,
                "Supervised and unsupervised training pipelines", BigDecimal.valueOf(40),
                SkillImportance.HIGH, "Core modeling skill"
        );

        RoleDtos.JobRoleDto mlRole = roleService.createCustomRole(userAId, new RoleDtos.CreateCustomRoleRequest(
                "ML Engineer Custom " + suffix,
                "Builds and evaluates ML models.",
                "Data & AI",
                "Entry-Level",
                null,
                List.of(mlSpec, statsSpec, pythonSpec), // intentionally out of dependency order
                "TEST",
                true
        ));

        assessmentGenerationService.generateAssessmentForRole(
                mlRole.id(), userAId, new AssessmentDtos.GenerateAssessmentRequest("Intermediate", 2, true));

        // Attempt 1: fail Python + ML, skip Statistics -> Python/Stats must come BEFORE ML Algorithms!
        AssessmentDtos.AttemptDetailResponse att1 = assessmentService.startAttempt(userAId, mlRole.id());
        for (AssessmentDtos.QuestionView q : att1.questions()) {
            if (q.skillName().contains("Python")) {
                assessmentService.submitAnswer(userAId, att1.attemptId(), new AssessmentDtos.SubmitAnswerRequest(q.id(), "invalid"));
            } else if (q.skillName().contains("Machine Learning")) {
                assessmentService.submitAnswer(userAId, att1.attemptId(), new AssessmentDtos.SubmitAnswerRequest(q.id(), "invalid"));
            }
        }
        assessmentService.completeAttempt(userAId, att1.attemptId());

        RoadmapDtos.LearningRoadmapResponse r1 = roadmapService.getRoadmapForAttempt(userAId, att1.attemptId());
        assertEquals(1, r1.versionNumber());
        int pythonOrder = orderOfSkill(r1, "Python");
        int statsOrder = orderOfSkill(r1, "Statistics");
        int mlOrder = orderOfSkill(r1, "Machine Learning");
        assertTrue(pythonOrder < mlOrder, "Incomplete Python skill must appear before Machine Learning");
        assertTrue(statsOrder < mlOrder, "Incomplete Statistics skill must appear before Machine Learning");

        // Attempt 2: Ace Python (CONCEPT_CHECK='B' / coding), keep ML weak
        AssessmentDtos.AttemptDetailResponse att2 = assessmentService.startAttempt(userAId, mlRole.id());
        for (AssessmentDtos.QuestionView q : att2.questions()) {
            if (q.skillName().contains("Python")) {
                String ans = q.questionType() == QuestionType.CONCEPT_CHECK
                        ? "B"
                        : "def summarize_metrics(records):\n    if not records:\n        return 0\n    total = 0\n    for r in records:\n        total += r\n    return total / len(records)\n";
                assessmentService.submitAnswer(userAId, att2.attemptId(), new AssessmentDtos.SubmitAnswerRequest(q.id(), ans));
            } else if (q.skillName().contains("Machine Learning")) {
                assessmentService.submitAnswer(userAId, att2.attemptId(), new AssessmentDtos.SubmitAnswerRequest(q.id(), "weak"));
            }
        }
        assessmentService.completeAttempt(userAId, att2.attemptId());

        // Explicitly generate roadmap for Attempt 2 via controller
        mockMvc.perform(post("/api/roadmaps/generate")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\":" + att2.attemptId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionNumber", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.current", is(true)))
                .andExpect(jsonPath("$.history", hasSize(greaterThanOrEqualTo(2))));

        // History retains version 1 as well
        List<RoadmapDtos.RoadmapHistorySummaryDto> history = roadmapService.listRoadmapHistory(userAId, mlRole.id());
        assertTrue(history.size() >= 2);
        assertTrue(history.stream().anyMatch(h -> h.versionNumber() == 1 && !h.current()));
        assertTrue(history.stream().anyMatch(h -> h.current()));
    }

    @Test
    void validatorRejectsAiMarkingCompletedInventedSkillsAndCycles() {
        Skill java = skillRepository.findByCode("JAVA_FUNDAMENTALS").orElseThrow();
        Skill sql = skillRepository.findByCode("SQL").orElseThrow();
        Map<String, Skill> validMap = Map.of(java.getCode(), java, sql.getCode(), sql);

        // Reject AI attempting to mark a module completed
        String completedCheatJson = """
                {
                  "title": "Cheat Roadmap",
                  "summary": "Summary",
                  "modules": [
                    {
                      "skillCode": "SQL",
                      "title": "SQL Module",
                      "completed": true,
                      "difficulty": "INTERMEDIATE",
                      "estimatedMinutes": 45,
                      "learningObjectives": ["Objective"],
                      "learningTopics": ["Joins"],
                      "practicalAssignment": "Write join query",
                      "resources": [{"title":"Docs","resourceType":"DOCUMENTATION","description":"Desc","estimatedMinutes":15}]
                    }
                  ]
                }
                """;
        assertThrows(IllegalArgumentException.class, () -> roadmapValidator.parseAndValidate(completedCheatJson, validMap));

        // Reject invented skill not in role
        String badSkillJson = """
                {
                  "title": "Invalid Skill Roadmap",
                  "summary": "Summary",
                  "modules": [
                    {
                      "skillCode": "QUANTUM_TELEPORTATION",
                      "title": "Fake Module",
                      "difficulty": "INTERMEDIATE",
                      "estimatedMinutes": 45,
                      "learningObjectives": ["Objective"],
                      "learningTopics": ["Topic"],
                      "practicalAssignment": "Build thing",
                      "resources": [{"title":"Docs","resourceType":"DOCUMENTATION","description":"Desc","estimatedMinutes":15}]
                    }
                  ]
                }
                """;
        assertThrows(IllegalArgumentException.class, () -> roadmapValidator.parseAndValidate(badSkillJson, validMap));

        // Reject circular prerequisite cycle: JAVA_FUNDAMENTALS <-> SQL
        String cycleJson = """
                {
                  "title": "Cyclic Roadmap",
                  "summary": "Summary",
                  "modules": [
                    {
                      "skillCode": "JAVA_FUNDAMENTALS",
                      "title": "Java",
                      "difficulty": "INTERMEDIATE",
                      "estimatedMinutes": 45,
                      "prerequisiteSkillCodes": ["SQL"],
                      "learningObjectives": ["Obj"],
                      "learningTopics": ["Topic"],
                      "practicalAssignment": "Build",
                      "resources": [{"title":"Docs","resourceType":"DOCUMENTATION","description":"Desc","estimatedMinutes":15}]
                    },
                    {
                      "skillCode": "SQL",
                      "title": "SQL",
                      "difficulty": "INTERMEDIATE",
                      "estimatedMinutes": 45,
                      "prerequisiteSkillCodes": ["JAVA_FUNDAMENTALS"],
                      "learningObjectives": ["Obj"],
                      "learningTopics": ["Topic"],
                      "practicalAssignment": "Build",
                      "resources": [{"title":"Docs","resourceType":"DOCUMENTATION","description":"Desc","estimatedMinutes":15}]
                    }
                  ]
                }
                """;
        assertThrows(IllegalArgumentException.class, () -> roadmapValidator.parseAndValidate(cycleJson, validMap));
    }

    @Test
    void mockedAiGeneratesValidatedPersonalizedRoadmapModules() {
        RoleDtos.JobRoleDto javaIntern = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow();

        AssessmentDtos.AttemptDetailResponse attempt = assessmentService.startAttempt(userAId, javaIntern.id());
        assessmentService.completeAttempt(userAId, attempt.attemptId());

        when(aiClient.isConfigured()).thenReturn(true);
        when(aiClient.getProviderName()).thenReturn("gemini");
        when(aiClient.getModelName()).thenReturn("gemini-2.5-flash");

        String aiRoadmapJson = """
                {
                  "title": "AI-Personalized Java Backend Readiness Path",
                  "summary": "Targets unassessed core skills first before expanding into advanced persistence.",
                  "modules": [
                    {
                      "skillCode": "JAVA_FUNDAMENTALS",
                      "title": "Mastering Java Collections & Immutability",
                      "difficulty": "INTERMEDIATE",
                      "estimatedMinutes": 80,
                      "prerequisiteSkillCodes": [],
                      "prerequisitesSummary": "Start here",
                      "learningObjectives": ["Master equals/hashCode contracts", "Use Stream pipelines safely"],
                      "learningTopics": ["Integer cache vs equals", "Null-safe Optional chains"],
                      "practiceExercises": ["Implement value-object equality suite"],
                      "practicalAssignment": "Create an immutable StudentRecord service with unit tests.",
                      "resources": [
                        {
                          "title": "Dev.java Core Language Guide",
                          "resourceType": "DOCUMENTATION",
                          "provider": "Oracle",
                          "url": "https://dev.java/learn/",
                          "description": "Official Java language & collections fundamentals.",
                          "estimatedMinutes": 35
                        }
                      ]
                    }
                  ]
                }
                """;
        when(aiClient.requestStructuredJson(anyString(), anyString())).thenReturn(aiRoadmapJson);

        RoadmapDtos.LearningRoadmapResponse generated = roadmapService.generateRoadmap(
                userAId, new RoadmapDtos.GenerateRoadmapRequest(javaIntern.id(), attempt.attemptId()));

        assertEquals("AI-Personalized Java Backend Readiness Path", generated.title());
        assertEquals("HYBRID", generated.generationSource());
        assertTrue(generated.modules().stream()
                .anyMatch(m -> m.title().equals("Mastering Java Collections & Immutability")));
    }

    @Test
    void interactiveSqlPythonMlAndNetworkingExercisesEvaluateInModule() {
        String suffix = UUID.randomUUID().toString().substring(0, 5);
        RoleDtos.JobRoleDto multiRole = roleService.createCustomRole(userAId, new RoleDtos.CreateCustomRoleRequest(
                "Platform & AI Engineer " + suffix,
                "Covers SQL, Networking, Python, and ML.",
                "Engineering",
                "Intermediate",
                null,
                List.of(
                        new RoleDtos.AnalyzedSkillItem("SQL Analytics " + suffix, SkillCategory.TECHNICAL,
                                "Relational SQL joins and queries", BigDecimal.valueOf(25), SkillImportance.HIGH, "Queries"),
                        new RoleDtos.AnalyzedSkillItem("Networking Diagnostics " + suffix, SkillCategory.TECHNICAL,
                                "DNS, TCP ports, and HTTP connectivity diagnostics", BigDecimal.valueOf(25), SkillImportance.HIGH, "Infra"),
                        new RoleDtos.AnalyzedSkillItem("Python Data Processing " + suffix, SkillCategory.TECHNICAL,
                                "Python data cleaning and transformation", BigDecimal.valueOf(25), SkillImportance.HIGH, "Python"),
                        new RoleDtos.AnalyzedSkillItem("Machine Learning Pipelines " + suffix, SkillCategory.TECHNICAL,
                                "Train and evaluate scikit-learn classification models", BigDecimal.valueOf(25), SkillImportance.HIGH, "ML")
                ),
                "TEST",
                true
        ));

        assessmentGenerationService.generateAssessmentForRole(
                multiRole.id(), userAId, new AssessmentDtos.GenerateAssessmentRequest("Intermediate", 2, true));
        AssessmentDtos.AttemptDetailResponse att = assessmentService.startAttempt(userAId, multiRole.id());
        assessmentService.completeAttempt(userAId, att.attemptId());

        RoadmapDtos.LearningRoadmapResponse roadmap = roadmapService.getRoadmapForAttempt(userAId, att.attemptId());
        assertEquals(4, roadmap.modules().size());

        // 1. SQL interactive LEFT JOIN exercise evaluates cleanly in sandbox
        RoadmapDtos.RoadmapModuleDto sqlMod = roadmap.modules().stream()
                .filter(m -> m.skillName().contains("SQL")).findFirst().orElseThrow();
        RoadmapDtos.InteractiveExerciseDto sqlJoinEx = sqlMod.interactiveExercises().stream()
                .filter(e -> e.questionType() == QuestionType.SQL_TASK).findFirst().orElseThrow();
        RoadmapDtos.LearningRoadmapResponse afterSql = roadmapService.submitExercise(
                userAId,
                sqlJoinEx.id(),
                new RoadmapDtos.SubmitExerciseRequest(
                        "SELECT d.name AS department_name, COUNT(e.id) AS employee_count FROM departments d LEFT JOIN employees e ON d.id = e.department_id GROUP BY d.id, d.name ORDER BY employee_count DESC, d.name ASC",
                        90));
        RoadmapDtos.InteractiveExerciseDto gradedSql = findExercise(afterSql, sqlJoinEx.id());
        assertTrue(gradedSql.passed());

        // 2. Networking connectivity scenario exercise evaluates cleanly
        RoadmapDtos.RoadmapModuleDto netMod = roadmap.modules().stream()
                .filter(m -> m.skillName().contains("Networking")).findFirst().orElseThrow();
        RoadmapDtos.InteractiveExerciseDto netEx = netMod.interactiveExercises().get(0);
        RoadmapDtos.LearningRoadmapResponse afterNet = roadmapService.submitExercise(
                userAId,
                netEx.id(),
                new RoadmapDtos.SubmitExerciseRequest(
                        "First check DNS resolution with dig and nslookup, test port reachability using ss and curl with firewall checks, and inspect container logs for TLS timeouts.",
                        75));
        assertTrue(findExercise(afterNet, netEx.id()).passed());
    }

    private RoadmapDtos.LearningRoadmapResponse solveModuleExercises(RoadmapDtos.RoadmapModuleDto mod) {
        RoadmapDtos.LearningRoadmapResponse latest = null;
        for (RoadmapDtos.InteractiveExerciseDto ex : mod.interactiveExercises()) {
            String answer = switch (ex.questionType()) {
                case CONCEPT_CHECK -> ex.title().contains("ArrayList") ? "B"
                        : ex.title().contains("SQL") ? "A" : "B";
                case SQL_TASK ->
                        "SELECT d.name AS department_name, COUNT(e.id) AS employee_count FROM departments d LEFT JOIN employees e ON d.id = e.department_id GROUP BY d.id, d.name ORDER BY employee_count DESC, d.name ASC";
                case DEBUGGING -> ex.title().contains("Null-Safe String")
                        ? "public boolean isAdmin(String role) { return \"ADMIN\".equals(role); }"
                        : "if (input == null) throw new IllegalArgumentException();";
                case CODING_TASK -> ex.title().contains("Inheritance")
                        ? "interface Shape { double area(); } class Circle implements Shape { @Override public double area() { return 1.0; } } class Rectangle implements Shape { @Override public double area() { return 2.0; } }"
                        : ex.title().contains("Collection Filtering")
                            ? "public int countActiveNames(List<String> names, String target) { if (names == null || target == null) return 0; int c = 0; for (String n : names) { if (target.equals(n)) c++; } return c; }"
                            : "public void reverse(int[] arr) { int left = 0, right = arr.length - 1; while (left < right) { int t = arr[left]; arr[left++] = arr[right]; arr[right--] = t; } }";
                default ->
                        "Always validate inputs cleanly, add structured error logs, test edge cases with assert checks, automate CI review, and avoid skipping validation checks.";
            };
            latest = roadmapService.submitExercise(
                    userAId, ex.id(), new RoadmapDtos.SubmitExerciseRequest(answer, 60));
            RoadmapDtos.InteractiveExerciseDto graded = findExercise(latest, ex.id());
            assertTrue(graded.passed(),
                    "Exercise '" + ex.title() + "' (" + ex.questionType() + ") failed: " + graded.evaluationFeedback());
        }
        return latest;
    }

    private RoadmapDtos.InteractiveExerciseDto findExercise(RoadmapDtos.LearningRoadmapResponse resp, Long exId) {
        return resp.modules().stream()
                .flatMap(m -> m.interactiveExercises().stream())
                .filter(e -> e.id().equals(exId))
                .findFirst()
                .orElseThrow();
    }

    private int orderOfSkill(RoadmapDtos.LearningRoadmapResponse roadmap, String partialSkillName) {
        return roadmap.modules().stream()
                .filter(m -> m.skillName().contains(partialSkillName))
                .findFirst()
                .orElseThrow()
                .moduleOrder();
    }
}
