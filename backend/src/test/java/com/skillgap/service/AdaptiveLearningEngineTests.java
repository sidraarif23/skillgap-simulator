package com.skillgap.service;

import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.dto.AdaptiveDtos;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.RoadmapDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.model.enums.*;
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
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AdaptiveLearningEngineTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private AssessmentService assessmentService;

    @Autowired
    private LearningRoadmapService roadmapService;

    @Autowired
    private AdaptiveLearningService adaptiveService;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    private String token;
    private Long userId;
    private Long javaInternId;

    @BeforeEach
    void setup() {
        when(aiClient.isConfigured()).thenReturn(false);

        String email = "adaptive." + UUID.randomUUID().toString().substring(0, 8) + "@skillgap.edu";
        AuthDtos.AuthResponse auth = authService.register(
                new AuthDtos.RegisterRequest("Adaptive Learner", email, "password123", UserRole.STUDENT));
        this.token = auth.token();
        this.userId = auth.user().id();
        this.javaInternId = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow().id();
    }

    @Test
    void adaptiveRoadmapUpdatesOnImprovementNewlyAssessedAndPreservesCompletedHistory() throws Exception {
        // Attempt 1:
        // - JAVA_FUNDAMENTALS: 100% (DEMONSTRATED)
        // - OOP: ~33% (NEEDS_IMPROVEMENT)
        // - SQL: ~30% (NEEDS_IMPROVEMENT)
        // - DATA_STRUCTURES: Untested
        AssessmentDtos.AttemptDetailResponse att1 = assessmentService.startAttempt(userId, javaInternId);
        for (AssessmentDtos.QuestionView q : att1.questions()) {
            switch (q.skillName()) {
                case "Java Fundamentals" -> submitCorrectAnswer(att1.attemptId(), q);
                case "Object-Oriented Programming" -> {
                    if (q.title().equals("Runtime Polymorphism Dispatch")) {
                        assessmentService.submitAnswer(userId, att1.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "B"));
                    } else {
                        assessmentService.submitAnswer(userId, att1.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "wrong"));
                    }
                }
                case "SQL & Relational Queries" -> {
                    if (q.title().equals("WHERE vs HAVING in SQL")) {
                        assessmentService.submitAnswer(userId, att1.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
                    } else {
                        assessmentService.submitAnswer(userId, att1.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "SELECT 1"));
                    }
                }
                default -> {
                    // Leave DATA_STRUCTURES untested
                }
            }
        }
        assessmentService.completeAttempt(userId, att1.attemptId());

        RoadmapDtos.LearningRoadmapResponse v1 = roadmapService.getRoadmapForAttempt(userId, att1.attemptId());
        assertEquals(1, v1.versionNumber());

        RoadmapDtos.RoadmapModuleDto oopV1 = findModule(v1, "OOP");
        RoadmapDtos.RoadmapModuleDto sqlV1 = findModule(v1, "SQL");
        RoadmapDtos.RoadmapModuleDto dsV1 = findModule(v1, "DATA_STRUCTURES");
        assertEquals(ModulePriority.HIGH, oopV1.priority());
        assertEquals(Difficulty.BEGINNER, oopV1.difficulty());
        assertEquals(ModulePriority.HIGH, sqlV1.priority());
        assertEquals(Difficulty.BEGINNER, sqlV1.difficulty());
        assertEquals(ModulePriority.MEDIUM, dsV1.priority());

        // Complete all learning activities for OOP module on v1
        completeModuleThroughActivities(oopV1, "Completed Shape polymorphism exercises and billing engine mini-project cleanly.");

        // Crucial rule: completing a learning module NEVER automatically marks official skill as DEMONSTRATED
        AdaptiveDtos.AdaptiveProgressDashboardDto midDash = adaptiveService.getProgressDashboard(userId, javaInternId);
        AdaptiveDtos.SkillAdaptationStatusDto midOop = findDashSkill(midDash, "OOP");
        assertEquals(ProficiencyStatus.NEEDS_IMPROVEMENT, midOop.currentStatus());
        assertTrue(midOop.moduleCompleted());
        assertTrue(midOop.practiceReadyForReassessment());
        assertEquals(1, midDash.completedRoadmapModules());

        // Avoid unnecessary regeneration when assessment evidence has NOT changed
        AdaptiveDtos.AdaptiveRoadmapResultDto noOpAdapt = adaptiveService.adaptRoadmap(
                userId, new AdaptiveDtos.AdaptRoadmapRequest(javaInternId, false));
        assertFalse(noOpAdapt.adapted());
        assertEquals(1, noOpAdapt.roadmap().versionNumber());

        // Attempt 2 (Reassessment):
        // - JAVA_FUNDAMENTALS: 100% (stays DEMONSTRATED)
        // - OOP: 100% -> Newly DEMONSTRATED!
        // - SQL: ~67% (2 of 3 correct) -> Improved +33% (still NEEDS_IMPROVEMENT <75%, steps up to INTERMEDIATE)
        // - DATA_STRUCTURES: assessed for the first time at ~50% -> Newly Assessed (UNTESTED -> NEEDS_IMPROVEMENT)
        AssessmentDtos.AttemptDetailResponse att2 = assessmentService.startAttempt(userId, javaInternId);
        for (AssessmentDtos.QuestionView q : att2.questions()) {
            switch (q.skillName()) {
                case "Java Fundamentals", "Object-Oriented Programming" -> submitCorrectAnswer(att2.attemptId(), q);
                case "SQL & Relational Queries" -> {
                    if (!q.title().equals("Department Average Salary Aggregation")) {
                        submitCorrectAnswer(att2.attemptId(), q);
                    } else {
                        assessmentService.submitAnswer(userId, att2.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "SELECT name FROM departments"));
                    }
                }
                case "Basic Data Structures" -> {
                    if (q.title().equals("Collection Operations Time Complexity")) {
                        assessmentService.submitAnswer(userId, att2.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "B"));
                    } else {
                        assessmentService.submitAnswer(userId, att2.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "public boolean hasDuplicates(int[] nums) { return false; }"));
                    }
                }
                default -> { }
            }
        }
        assessmentService.completeAttempt(userId, att2.attemptId());

        // Verify v2 adapted roadmap exists while v1 history + completed OOP module are preserved
        RoadmapDtos.LearningRoadmapResponse v2 = roadmapService.getCurrentRoadmap(userId, javaInternId);
        assertEquals(2, v2.versionNumber());
        assertTrue(v2.current());
        assertEquals(2, v2.history().size());

        RoadmapDtos.RoadmapModuleDto oopV2 = findModule(v2, "OOP");
        assertEquals(ProficiencyStatus.DEMONSTRATED, oopV2.proficiencyStatus());
        assertEquals(ModulePriority.LOW, oopV2.priority());
        assertEquals(Difficulty.ADVANCED, oopV2.difficulty());
        assertEquals("PROMOTE_TO_ADVANCED", oopV2.adaptationAction());
        assertTrue(oopV2.adaptationReason().contains("Demonstrated") && oopV2.adaptationReason().contains("Advanced"));

        RoadmapDtos.RoadmapModuleDto sqlV2 = findModule(v2, "SQL");
        assertEquals(ProficiencyStatus.NEEDS_IMPROVEMENT, sqlV2.proficiencyStatus());
        assertEquals(ModulePriority.HIGH, sqlV2.priority());
        assertEquals(Difficulty.INTERMEDIATE, sqlV2.difficulty());
        assertEquals("REDUCE_BEGINNER_INTENSIFY_INTERMEDIATE", sqlV2.adaptationAction());
        assertTrue(sqlV2.adaptationReason().contains("Removed unnecessary beginner"));

        RoadmapDtos.RoadmapModuleDto dsV2 = findModule(v2, "DATA_STRUCTURES");
        assertEquals(ProficiencyStatus.NEEDS_IMPROVEMENT, dsV2.proficiencyStatus());
        assertEquals(ModulePriority.HIGH, dsV2.priority());
        assertEquals("RECALIBRATE_NEWLY_ASSESSED", dsV2.adaptationAction());

        // Progress Dashboard API reflects newly demonstrated, improved, newly assessed, and preserved historical completed modules
        mockMvc.perform(get("/api/progress/dashboard?roleId=" + javaInternId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentAttemptNumber", is(2)))
                .andExpect(jsonPath("$.adaptationNeeded", is(false)))
                .andExpect(jsonPath("$.totalCompletedModulesAcrossHistory", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.newlyDemonstratedSkills", hasItem(containsString("Object-Oriented"))))
                .andExpect(jsonPath("$.improvedSkills", hasItem(containsString("SQL"))))
                .andExpect(jsonPath("$.newlyAssessedSkills", hasItem(containsString("Data Structures"))));

        // Calling /api/roadmaps/adapt without new changes does NOT regenerate v3
        mockMvc.perform(post("/api/roadmaps/adapt")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":" + javaInternId + ",\"force\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adapted", is(false)))
                .andExpect(jsonPath("$.roadmap.versionNumber", is(2)));
    }

    @Test
    void detectsRegressionAndPersistentWeaknessDeterministically() {
        // Attempt 1: Java Fundamentals DEMONSTRATED (100%), SQL persistent weakness (~30%)
        AssessmentDtos.AttemptDetailResponse att1 = assessmentService.startAttempt(userId, javaInternId);
        for (AssessmentDtos.QuestionView q : att1.questions()) {
            if (q.skillName().equals("Java Fundamentals")) {
                submitCorrectAnswer(att1.attemptId(), q);
            } else if (q.skillName().equals("SQL & Relational Queries") && q.title().equals("WHERE vs HAVING in SQL")) {
                assessmentService.submitAnswer(userId, att1.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
            }
        }
        assessmentService.completeAttempt(userId, att1.attemptId());

        // Attempt 2: Java Fundamentals regresses to 0% (wrong answer), SQL stays ~30% (persistent weakness)
        AssessmentDtos.AttemptDetailResponse att2 = assessmentService.startAttempt(userId, javaInternId);
        for (AssessmentDtos.QuestionView q : att2.questions()) {
            if (q.skillName().equals("Java Fundamentals") && q.title().equals("String Pool & Reference Equality")) {
                assessmentService.submitAnswer(userId, att2.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "D"));
            } else if (q.skillName().equals("SQL & Relational Queries") && q.title().equals("WHERE vs HAVING in SQL")) {
                assessmentService.submitAnswer(userId, att2.attemptId(),
                        new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
            }
        }
        assessmentService.completeAttempt(userId, att2.attemptId());

        AdaptiveDtos.AdaptiveProgressDashboardDto dash = adaptiveService.getProgressDashboard(userId, javaInternId);
        assertTrue(dash.regressedSkills().stream().anyMatch(s -> s.contains("Java Fundamentals")));
        assertTrue(dash.persistentWeaknesses().stream().anyMatch(s -> s.contains("SQL")));

        RoadmapDtos.LearningRoadmapResponse v2 = roadmapService.getCurrentRoadmap(userId, javaInternId);
        RoadmapDtos.RoadmapModuleDto javaV2 = findModule(v2, "JAVA_FUNDAMENTALS");
        RoadmapDtos.RoadmapModuleDto sqlV2 = findModule(v2, "SQL");

        assertEquals(ModulePriority.HIGH, javaV2.priority());
        assertEquals("RECOVER_REGRESSION", javaV2.adaptationAction());
        assertEquals(ProficiencyStatus.DEMONSTRATED, javaV2.previousProficiencyStatus());

        assertEquals(ModulePriority.HIGH, sqlV2.priority());
        assertEquals("REINFORCE_PERSISTENT_WEAKNESS", sqlV2.adaptationAction());
    }

    private void submitCorrectAnswer(Long attemptId, AssessmentDtos.QuestionView q) {
        String ans = switch (q.title()) {
            case "String Pool & Reference Equality", "Runtime Polymorphism Dispatch", "Collection Operations Time Complexity" -> "B";
            case "WHERE vs HAVING in SQL" -> "A";
            case "Fix Array Loop & Integer Division Bug" ->
                    "public double average(int[] marks) { int sum = 0; for (int i = 0; i < marks.length; i++) { sum += marks[i]; } return (double) sum / marks.length; }";
            case "Count Vowels Safely" ->
                    "public int countVowels(String text) { if (text == null || text.isEmpty()) return 0; String s = text.toLowerCase(); int count = 0; for (int i = 0; i < s.length(); i++) { char ch = s.charAt(i); if (ch=='a'||ch=='e'||ch=='i'||ch=='o'||ch=='u') count++; } return count; }";
            case "Fix Encapsulation & Constructor Chaining" ->
                    "class SavingsAccount extends Account { private double interestRate; public SavingsAccount(double balance, double rate) { super(balance); this.interestRate = rate; } }";
            case "Implement DiscountPolicy Interface" ->
                    "public class StudentDiscount implements DiscountPolicy { public double applyDiscount(double price) { if (price < 0) throw new IllegalArgumentException(); return price * 0.85; } }";
            case "High-Earning Employees Query" ->
                    "SELECT name, salary FROM employees WHERE salary > 60000 ORDER BY salary DESC";
            case "Department Average Salary Aggregation" ->
                    "SELECT d.name AS department_name, AVG(e.salary) AS avg_salary FROM departments d JOIN employees e ON d.id = e.department_id GROUP BY d.id, d.name ORDER BY d.name ASC";
            case "Fix Binary Search Infinite Loop" ->
                    "int left = 0, right = arr.length - 1; while (left <= right) { int mid = left + (right - left) / 2; if (arr[mid] == target) return mid; if (arr[mid] < target) left = mid + 1; else right = mid - 1; }";
            case "Detect Duplicates in O(n) Time" ->
                    "import java.util.HashSet; public boolean hasDuplicates(int[] nums) { HashSet<Integer> seen = new HashSet<Integer>(); for (int n : nums) { if (!seen.add(n)) return true; } return false; }";
            default -> "B";
        };
        assessmentService.submitAnswer(userId, attemptId, new AssessmentDtos.SubmitAnswerRequest(q.id(), ans));
    }

    private void completeModuleThroughActivities(RoadmapDtos.RoadmapModuleDto mod, String notes) {
        roadmapService.startModule(userId, mod.id());
        for (RoadmapDtos.LearningResourceDto res : mod.resources()) {
            roadmapService.markResourceStudied(userId, mod.id(), res.id(),
                    new RoadmapDtos.MarkResourceStudiedRequest(true, 30));
        }
        for (RoadmapDtos.InteractiveExerciseDto ex : mod.interactiveExercises()) {
            String ans = switch (ex.questionType()) {
                case CONCEPT_CHECK -> "B";
                case CODING_TASK -> ex.title().contains("Inheritance")
                        ? "interface Shape { double area(); } class Circle implements Shape { @Override public double area() { return 1.0; } } class Rectangle implements Shape { @Override public double area() { return 2.0; } }"
                        : ex.title().contains("Salary")
                            ? "public class Employee { private double salary; public void setSalary(double salary) { if (salary < 0) throw new IllegalArgumentException(); this.salary = salary; } }"
                            : "public int countActiveNames(List<String> names, String target) { if (names == null || target == null) return 0; int c = 0; for (String n : names) { if (target.equals(n)) c++; } return c; }";
                default -> "Validated edge cases carefully and wrote assertions.";
            };
            roadmapService.submitExercise(userId, ex.id(), new RoadmapDtos.SubmitExerciseRequest(ans, 45));
        }
        if (mod.miniProject() != null) {
            roadmapService.submitMiniProject(userId, mod.miniProject().id(),
                    new RoadmapDtos.SubmitMiniProjectRequest(
                            "public interface NotificationChannel { void send(String msg); } public class EmailChannel implements NotificationChannel { private final String from; public EmailChannel(String f){ this.from = java.util.Objects.requireNonNull(f); } @Override public void send(String msg){ if(msg==null) throw new IllegalArgumentException(); } } Tested with assert cases.",
                            null, 120));
        }
        List<String> allKeys = mod.completionCriteria().stream()
                .map(RoadmapDtos.CompletionCriterionDto::key).toList();
        roadmapService.updateModuleChecklist(userId, mod.id(),
                new RoadmapDtos.UpdateModuleChecklistRequest(allKeys, notes));
        roadmapService.completeModule(userId, mod.id(), new RoadmapDtos.CompleteModuleRequest(notes));
    }

    private RoadmapDtos.RoadmapModuleDto findModule(RoadmapDtos.LearningRoadmapResponse roadmap, String skillCode) {
        return roadmap.modules().stream()
                .filter(m -> skillCode.equals(m.skillCode()))
                .findFirst()
                .orElseThrow();
    }

    private AdaptiveDtos.SkillAdaptationStatusDto findDashSkill(
            AdaptiveDtos.AdaptiveProgressDashboardDto dash, String skillCode) {
        return dash.skills().stream()
                .filter(s -> skillCode.equals(s.skillCode()))
                .findFirst()
                .orElseThrow();
    }
}
