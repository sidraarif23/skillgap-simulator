package com.skillgap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.ai.AssessmentGenerationService;
import com.skillgap.ai.QuestionGenerationValidator;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.Skill;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionType;
import com.skillgap.model.enums.SkillCategory;
import com.skillgap.model.enums.SkillImportance;
import com.skillgap.model.enums.UserRole;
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
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class DynamicAssessmentGenerationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private AssessmentService assessmentService;

    @Autowired
    private AssessmentGenerationService assessmentGenerationService;

    @Autowired
    private QuestionGenerationValidator questionGenerationValidator;

    @Autowired
    private SkillRepository skillRepository;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    private String token;
    private Long userId;

    @BeforeEach
    void setupUser() {
        String email = "assess.gen." + UUID.randomUUID().toString().substring(0, 8) + "@skillgap.edu";
        AuthDtos.AuthResponse auth = authService.register(
                new AuthDtos.RegisterRequest("Assessment Tester", email, "password123", UserRole.STUDENT));
        this.token = auth.token();
        this.userId = auth.user().id();
    }

    @Test
    void skillNatureSelectsAppropriateTaskTypes() {
        Skill sqlSkill = new Skill();
        sqlSkill.setCode("SQL");
        sqlSkill.setName("SQL Querying");
        sqlSkill.setDescription("Relational queries and joins");
        sqlSkill.setCategory(SkillCategory.SUPPORTING);
        assertTrue(assessmentGenerationService.selectTaskTypesForSkill(sqlSkill).contains(QuestionType.SQL_TASK));

        Skill devopsSkill = new Skill();
        devopsSkill.setCode("KUBERNETES");
        devopsSkill.setName("Kubernetes Deployment");
        devopsSkill.setDescription("Container orchestration YAML and probes");
        devopsSkill.setCategory(SkillCategory.TECHNICAL);
        List<QuestionType> devopsTypes = assessmentGenerationService.selectTaskTypesForSkill(devopsSkill);
        assertTrue(devopsTypes.contains(QuestionType.CONFIG_COMMAND_TASK));
        assertFalse(devopsTypes.contains(QuestionType.SQL_TASK));

        Skill codingSkill = new Skill();
        codingSkill.setCode("PYTHON_BACKEND");
        codingSkill.setName("Python Backend APIs");
        codingSkill.setDescription("Building REST endpoints");
        codingSkill.setCategory(SkillCategory.TECHNICAL);
        assertTrue(assessmentGenerationService.selectTaskTypesForSkill(codingSkill).contains(QuestionType.CODING_TASK));
    }

    @Test
    void startAttemptBlockedWhenIncompleteThenSucceedsWithMockedAiAndSnapshotPreserved() throws Exception {
        // Create a custom role with 2 new skills that have zero seeded questions
        RoleDtos.AnalyzedSkillItem skill1 = new RoleDtos.AnalyzedSkillItem(
                "Container Security " + UUID.randomUUID().toString().substring(0, 5),
                SkillCategory.TECHNICAL,
                "Securing Docker and Kubernetes workloads",
                BigDecimal.valueOf(50),
                SkillImportance.HIGH,
                "Prevents container privilege escalation"
        );
        RoleDtos.AnalyzedSkillItem skill2 = new RoleDtos.AnalyzedSkillItem(
                "Incident Response " + UUID.randomUUID().toString().substring(0, 5),
                SkillCategory.FOUNDATIONAL,
                "Triaging production reliability incidents",
                BigDecimal.valueOf(50),
                SkillImportance.HIGH,
                "Ensures SLA recovery"
        );

        RoleDtos.JobRoleDto role = roleService.createCustomRole(userId, new RoleDtos.CreateCustomRoleRequest(
                "Cloud Security Engineer " + UUID.randomUUID().toString().substring(0, 5),
                "Protects cloud infrastructure and Kubernetes workloads.",
                "Cloud & Security",
                "Entry-Level",
                null,
                List.of(skill1, skill2),
                "TEST",
                true
        ));

        // 1. Completeness validation blocks starting attempt before tasks exist
        assertThrows(ApiException.class, () -> assessmentService.startAttempt(userId, role.id()));

        mockMvc.perform(get("/api/roles/" + role.id() + "/assessment/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ready", is(false)))
                .andExpect(jsonPath("$.missingQuestions", greaterThanOrEqualTo(4)));

        // 2. Mock AI to generate 2 structured tasks per skill
        when(aiClient.isConfigured()).thenReturn(true);
        when(aiClient.getProviderName()).thenReturn("gemini");
        when(aiClient.getModelName()).thenReturn("gemini-2.5-flash");

        String uid = UUID.randomUUID().toString().substring(0, 6);
        String securityTasksJson = """
                {
                  "questions": [
                    {
                      "title": "Harden Container Execution %s",
                      "prompt": "Write a Dockerfile instruction pair enforcing non-root execution and readiness probe.",
                      "instructions": "Include USER and HEALTHCHECK directives without unsafe privileges.",
                      "hints": "Never run container apps as root.",
                      "questionType": "CONFIG_COMMAND_TASK",
                      "difficulty": "ADVANCED",
                      "starterCode": "FROM eclipse-temurin:21-jre\\n",
                      "maxScore": 10,
                      "explanation": "Non-root USER reduces blast radius and HEALTHCHECK validates readiness.",
                      "evaluationConfig": {
                        "rules": [
                          {"description": "Switch to non-root user", "pattern": "(?i)USER\\\\s+\\\\w+", "weight": 5},
                          {"description": "Define HEALTHCHECK", "pattern": "(?i)HEALTHCHECK", "weight": 5}
                        ],
                        "forbiddenPatterns": ["(?i)chmod\\\\s+777"]
                      }
                    },
                    {
                      "title": "Least Privilege IAM Check %s",
                      "prompt": "Which container security control prevents host kernel escalation?",
                      "instructions": "Select the strongest defense-in-depth option.",
                      "hints": "Avoid privileged flags.",
                      "questionType": "CONCEPT_CHECK",
                      "difficulty": "ADVANCED",
                      "starterCode": "",
                      "maxScore": 10,
                      "explanation": "Dropping Linux capabilities with runAsNonRoot enforces least privilege.",
                      "evaluationConfig": {
                        "options": [
                          {"key": "A", "text": "Run with --privileged=true"},
                          {"key": "B", "text": "Set runAsNonRoot and drop unnecessary Linux capabilities"},
                          {"key": "C", "text": "Mount /var/run/docker.sock writable"},
                          {"key": "D", "text": "Disable network policies"}
                        ],
                        "correctOption": "B"
                      }
                    }
                  ]
                }
                """.formatted(uid, uid);

        String incidentTasksJson = """
                {
                  "questions": [
                    {
                      "title": "Latency Spike Scenario %s",
                      "prompt": "Production pod restarts spike under load. Describe triage and circuit-breaker mitigation.",
                      "instructions": "Cover telemetry inspection and safe traffic containment.",
                      "hints": "Look at logs, metrics, and timeout/circuit controls.",
                      "questionType": "SCENARIO_TASK",
                      "difficulty": "ADVANCED",
                      "starterCode": "",
                      "maxScore": 10,
                      "explanation": "Observability logs guide safe timeout/circuit containment.",
                      "evaluationConfig": {
                        "minWords": 8,
                        "rubric": [
                          {"description": "Inspect telemetry", "requiredPatterns": ["(?i)(log|metric|trace)"], "points": 5},
                          {"description": "Contain failure", "requiredPatterns": ["(?i)(timeout|circuit|rollback)"], "points": 5}
                        ],
                        "forbiddenPatterns": []
                      }
                    },
                    {
                      "title": "Incident Postmortem Priority %s",
                      "prompt": "What makes an incident postmortem effective?",
                      "instructions": "Pick the blameless reliability engineering answer.",
                      "hints": "Focus on systemic safeguards.",
                      "questionType": "CONCEPT_CHECK",
                      "difficulty": "ADVANCED",
                      "starterCode": "",
                      "maxScore": 10,
                      "explanation": "Blameless root-cause timelines with tracked action items prevent repeats.",
                      "evaluationConfig": {
                        "options": [
                          {"key": "A", "text": "Assign personal blame to the deployer"},
                          {"key": "B", "text": "Identify systemic contributing factors and automated safeguards"},
                          {"key": "C", "text": "Delete error logs immediately"},
                          {"key": "D", "text": "Skip follow-up testing"}
                        ],
                        "correctOption": "B"
                      }
                    }
                  ]
                }
                """.formatted(uid, uid);

        when(aiClient.requestStructuredJson(anyString(), contains("Container Security")))
                .thenReturn(securityTasksJson);
        when(aiClient.requestStructuredJson(anyString(), contains("Incident Response")))
                .thenReturn(incidentTasksJson);

        MvcResult genRes = mockMvc.perform(post("/api/roles/" + role.id() + "/assessment/generate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\":\"Advanced\",\"tasksPerSkill\":2,\"regenerateMissingOnly\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ready", is(true)))
                .andExpect(jsonPath("$.totalQuestions", is(4)))
                .andExpect(jsonPath("$.generationSource", is("AI")))
                .andReturn();

        JsonNode genJson = objectMapper.readTree(genRes.getResponse().getContentAsString());
        assertTrue(genJson.get("ready").asBoolean());

        // 3. Reusing already generated questions avoids unnecessary AI calls
        reset(aiClient);
        mockMvc.perform(post("/api/roles/" + role.id() + "/assessment/generate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\":\"Advanced\",\"tasksPerSkill\":2,\"regenerateMissingOnly\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuestions", is(4)));
        verify(aiClient, never()).requestStructuredJson(anyString(), anyString());

        // 4. Start attempt -> snapshot created, instructions & hints & difficultyLabel present, no config leak
        AssessmentDtos.AttemptDetailResponse attempt = assessmentService.startAttempt(userId, role.id());
        assertEquals(4, attempt.questions().size());
        AssessmentDtos.QuestionView first = attempt.questions().get(0);
        assertNotNull(first.instructions());
        assertNotNull(first.hints());
        assertEquals("Advanced", first.difficultyLabel());

        // Verify answering works deterministically and report reads frozen snapshot cleanly
        for (AssessmentDtos.QuestionView q : attempt.questions()) {
            String answer = switch (q.questionType()) {
                case CONFIG_COMMAND_TASK -> "USER appuser\nHEALTHCHECK CMD curl -f http://localhost/health";
                case CONCEPT_CHECK -> "B";
                case SCENARIO_TASK -> "Inspect pod logs and metrics first, then enforce a strict timeout and circuit breaker.";
                default -> "B";
            };
            AssessmentDtos.SubmitAnswerResponse sub = assessmentService.submitAnswer(
                    userId, attempt.attemptId(), new AssessmentDtos.SubmitAnswerRequest(q.id(), answer));
            assertTrue(sub.correct());
        }

        // Reject unrelated question ID not in attempt snapshot
        assertThrows(ApiException.class, () ->
                assessmentService.submitAnswer(userId, attempt.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(999999L, "A")));

        var report = assessmentService.completeAttempt(userId, attempt.attemptId());
        assertEquals(4, report.questionEvidence().size());
        assertEquals(0, BigDecimal.valueOf(100.00).compareTo(report.overallScore()));
    }

    @Test
    void aiFailureFallsBackDeterministicallyAndPreventsDuplicates() {
        when(aiClient.isConfigured()).thenReturn(true);
        when(aiClient.getProviderName()).thenReturn("gemini");
        when(aiClient.getModelName()).thenReturn("gemini-2.5-flash");
        when(aiClient.requestStructuredJson(anyString(), anyString())).thenReturn("{invalid json");

        RoleDtos.AnalyzedSkillItem sqlSpec = new RoleDtos.AnalyzedSkillItem(
                "Analytics SQL " + UUID.randomUUID().toString().substring(0, 5),
                SkillCategory.TECHNICAL,
                "SQL queries for business analytics and department reporting",
                BigDecimal.valueOf(100),
                SkillImportance.HIGH,
                "Required for querying company datasets"
        );
        RoleDtos.JobRoleDto role = roleService.createCustomRole(userId, new RoleDtos.CreateCustomRoleRequest(
                "BI SQL Specialist " + UUID.randomUUID().toString().substring(0, 5),
                "Builds analytical SQL reports.",
                "Data",
                "Intermediate",
                null,
                List.of(sqlSpec),
                "TEST",
                true
        ));

        AssessmentDtos.AssessmentStatusResponse status = assessmentGenerationService.generateAssessmentForRole(
                role.id(), userId, new AssessmentDtos.GenerateAssessmentRequest("Intermediate", 2, true));

        assertTrue(status.ready());
        assertEquals(2, status.totalQuestions());

        AssessmentDtos.AttemptDetailResponse attempt = assessmentService.startAttempt(userId, role.id());
        assertEquals(2, attempt.questions().size());
        assertTrue(attempt.questions().stream().anyMatch(q -> q.questionType() == QuestionType.SQL_TASK));

        // Duplicate prevention check directly on validator
        Skill targetSkill = skillRepository.findById(attempt.questions().get(0).skillId()).orElseThrow();
        String duplicateTitle = attempt.questions().get(0).title();
        String duplicateJson = """
                {
                  "questions": [
                    {
                      "title": "%s",
                      "prompt": "Duplicate prompt",
                      "instructions": "Select B",
                      "questionType": "CONCEPT_CHECK",
                      "difficulty": "INTERMEDIATE",
                      "explanation": "Explanation text here.",
                      "evaluationConfig": {
                        "options": [{"key":"A","text":"One"},{"key":"B","text":"Two"}],
                        "correctOption": "B"
                      }
                    }
                  ]
                }
                """.formatted(duplicateTitle);

        assertThrows(IllegalArgumentException.class, () ->
                questionGenerationValidator.parseAndValidate(
                        duplicateJson,
                        targetSkill,
                        List.of(QuestionType.CONCEPT_CHECK, QuestionType.SQL_TASK, QuestionType.DEBUGGING),
                        Difficulty.INTERMEDIATE,
                        1
                ));
    }

    @Test
    void javaDeveloperInternAssessmentRemainsUnchanged() {
        RoleDtos.JobRoleDto javaIntern = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow();

        AssessmentDtos.AssessmentStatusResponse status =
                assessmentGenerationService.generateAssessmentForRole(javaIntern.id(), userId, null);

        assertTrue(status.ready());
        assertEquals(12, status.totalQuestions());
        assertEquals("SEEDED", status.generationSource());
    }
}
