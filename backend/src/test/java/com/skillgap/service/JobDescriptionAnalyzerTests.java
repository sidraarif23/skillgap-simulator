package com.skillgap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.JobDescriptionDtos;
import com.skillgap.model.enums.SkillMatchStatus;
import com.skillgap.model.enums.UserRole;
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
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class JobDescriptionAnalyzerTests {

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
    private LearningRoadmapService roadmapService;

    @Autowired
    private JobDescriptionAnalyzerService analyzerService;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    private String userAToken;
    private Long userAId;
    private String userBToken;
    private Long javaInternId;

    @BeforeEach
    void setup() {
        when(aiClient.isConfigured()).thenReturn(false);

        String suffixA = UUID.randomUUID().toString().substring(0, 8);
        AuthDtos.AuthResponse authA = authService.register(
                new AuthDtos.RegisterRequest("Candidate One", "jd.a." + suffixA + "@skillgap.edu", "password123", UserRole.STUDENT));
        this.userAToken = authA.token();
        this.userAId = authA.user().id();

        String suffixB = UUID.randomUUID().toString().substring(0, 8);
        AuthDtos.AuthResponse authB = authService.register(
                new AuthDtos.RegisterRequest("Candidate Two", "jd.b." + suffixB + "@skillgap.edu", "password123", UserRole.STUDENT));
        this.userBToken = authB.token();

        this.javaInternId = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow().id();
    }

    @Test
    void analyzesJavaDeveloperInternJdAgainstVerifiedEvidenceWithTransparentScores() {
        // Build mixed verified evidence:
        // - Java Fundamentals: 100% (DEMONSTRATED)
        // - SQL: ~30% (NEEDS_IMPROVEMENT)
        // - Object-Oriented Programming: skipped/untouched (UNTESTED)
        // - Data Structures: skipped/untouched (UNTESTED)
        AssessmentDtos.AttemptDetailResponse att = assessmentService.startAttempt(userAId, javaInternId);
        for (AssessmentDtos.QuestionView q : att.questions()) {
            switch (q.skillName()) {
                case "Java Fundamentals" -> submitCorrectAnswer(att.attemptId(), q);
                case "SQL & Relational Queries" -> {
                    if ("WHERE vs HAVING in SQL".equals(q.title())) {
                        assessmentService.submitAnswer(userAId, att.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "A"));
                    } else {
                        assessmentService.submitAnswer(userAId, att.attemptId(),
                                new AssessmentDtos.SubmitAnswerRequest(q.id(), "DELETE FROM employees"));
                    }
                }
                default -> {
                    // Leave OOP & Data Structures untested
                }
            }
        }
        assessmentService.completeAttempt(userAId, att.attemptId());
        roadmapService.getRoadmapForAttempt(userAId, att.attemptId());

        String sampleJd = "Looking for a Java Developer Intern with knowledge of Java, Spring Boot, REST APIs, PostgreSQL, Git and unit testing.";
        JobDescriptionDtos.JobDescriptionAnalysisResponse res = analyzerService.analyzeJobDescription(
                userAId, new JobDescriptionDtos.AnalyzeJobDescriptionRequest(sampleJd, javaInternId));

        assertNotNull(res.id());
        assertTrue(res.jobTitle().toLowerCase().contains("java developer intern"));
        assertFalse(res.requiredSkills().isEmpty());

        assertTrue(res.matchingDemonstratedSkills().stream().anyMatch(s -> s.toLowerCase().contains("java")));
        assertTrue(res.weakSkills().stream().anyMatch(s -> s.toLowerCase().contains("postgresql") || s.toLowerCase().contains("sql")));
        assertTrue(res.missingSkills().stream().anyMatch(s -> s.toLowerCase().contains("spring boot")));
        assertTrue(res.missingSkills().stream().anyMatch(s -> s.toLowerCase().contains("git")));

        assertTrue(res.comparisons().stream()
                .anyMatch(c -> c.matchStatus() == SkillMatchStatus.NOT_YET_EVALUATED));
        assertTrue(res.jobReadinessScore().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(res.jobReadinessScore().compareTo(BigDecimal.valueOf(100)) < 0);
        assertNotNull(res.generalReadinessScore());
        assertNotNull(res.calculationFormula());
        assertTrue(res.calculationBreakdown().contains("2.00"));
        assertFalse(res.priorityRecommendations().isEmpty());
        assertFalse(res.suggestedRoadmapModifications().isEmpty());

        // Stored in user history
        assertEquals(1, analyzerService.listAnalyses(userAId).size());
        JobDescriptionDtos.JobDescriptionAnalysisResponse fetched = analyzerService.getAnalysis(userAId, res.id());
        assertEquals(sampleJd, fetched.originalDescription());
        assertEquals(res.jobReadinessScore(), fetched.jobReadinessScore());
    }

    @Test
    void neverMarksSkillDemonstratedWithoutOfficialAssessmentEvidence() {
        // User has zero completed assessments even though text mentions Java, Python, SQL, Git
        String jdWithClaims = """
                Acme Cloud Labs - Backend Software Engineer Intern
                Even though my resume mentions Java, Spring Boot, PostgreSQL, Docker, and Git:
                Required Skills: Java, Spring Boot, PostgreSQL, REST APIs
                Preferred Skills: Docker, JUnit
                Tools: Git, Maven
                Responsibilities: Build backend APIs and write tests.
                Experience: 0-1 years
                """;

        JobDescriptionDtos.JobDescriptionAnalysisResponse res = analyzerService.analyzeJobDescription(
                userAId, new JobDescriptionDtos.AnalyzeJobDescriptionRequest(jdWithClaims, javaInternId));

        assertEquals(0, res.demonstratedCount());
        assertTrue(res.matchingDemonstratedSkills().isEmpty());
        assertEquals(0, res.jobReadinessScore().compareTo(BigDecimal.ZERO.setScale(2)));
        assertTrue(res.comparisons().stream().noneMatch(c -> c.matchStatus() == SkillMatchStatus.DEMONSTRATED));
        assertTrue(res.comparisons().stream()
                .allMatch(c -> c.matchStatus() == SkillMatchStatus.UNTESTED
                        || c.matchStatus() == SkillMatchStatus.NOT_YET_EVALUATED));
    }

    @Test
    void supportsValidAiJsonAndFallsBackSafelyOnMalformedAiOrLongDescriptions() {
        when(aiClient.isConfigured()).thenReturn(true);
        when(aiClient.requestStructuredJson(anyString(), anyString())).thenReturn("""
                {
                  "jobTitle": "Platform Java Intern",
                  "companyName": "Northstar FinTech",
                  "experienceExpectations": "Final year CS student or 0-1 years internship experience",
                  "requiredSkills": ["Java", "SQL", "Object-Oriented Programming"],
                  "preferredSkills": ["Spring Boot", "JUnit"],
                  "toolsAndTechnologies": ["PostgreSQL", "Git", "Maven"],
                  "responsibilities": ["Implement REST endpoints", "Optimize relational SQL queries"]
                }
                """);

        String longJd = "Platform Java Intern at Northstar FinTech.\nRequired: Java, SQL, Object-Oriented Programming.\n"
                + "Additional context: ".repeat(550);
        assertTrue(longJd.length() > 10000);

        JobDescriptionDtos.JobDescriptionAnalysisResponse aiRes = analyzerService.analyzeJobDescription(
                userAId, new JobDescriptionDtos.AnalyzeJobDescriptionRequest(longJd, javaInternId));

        assertEquals("AI", aiRes.analysisSource());
        assertEquals("Platform Java Intern", aiRes.jobTitle());
        assertEquals("Northstar FinTech", aiRes.companyName());
        assertEquals(3, aiRes.requiredSkills().size());

        // Malformed AI output triggers fallback cleanly without failing the request
        when(aiClient.requestStructuredJson(anyString(), anyString())).thenReturn("{ broken json without closing brace");

        String validText = "Backend Java Developer Intern at Harbor Data. Required: Java, Spring Boot, PostgreSQL, REST APIs, Git.";
        JobDescriptionDtos.JobDescriptionAnalysisResponse fallbackRes = analyzerService.analyzeJobDescription(
                userAId, new JobDescriptionDtos.AnalyzeJobDescriptionRequest(validText, javaInternId));

        assertTrue(fallbackRes.analysisSource().startsWith("DETERMINISTIC"));
        assertTrue(fallbackRes.requiredSkills().stream().anyMatch(s -> s.equalsIgnoreCase("Java")));
        assertTrue(fallbackRes.requiredSkills().stream().anyMatch(s -> s.equalsIgnoreCase("Spring Boot")));
    }

    @Test
    void enforcesNoScrapingGuardValidationAndStrictUserDataIsolation() throws Exception {
        // 1. Bare URL rejected (never scrape external sites)
        String urlBody = objectMapper.writeValueAsString(
                new JobDescriptionDtos.AnalyzeJobDescriptionRequest("https://jobs.example.com/java-developer-intern", javaInternId));
        mockMvc.perform(post("/api/job-analyses")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(urlBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("not scraped")));

        // 2. Too-short description rejected
        String shortBody = objectMapper.writeValueAsString(
                new JobDescriptionDtos.AnalyzeJobDescriptionRequest("Java dev", javaInternId));
        mockMvc.perform(post("/api/job-analyses")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(shortBody))
                .andExpect(status().isBadRequest());

        // 3. Unauthenticated request rejected
        mockMvc.perform(get("/api/job-analyses"))
                .andExpect(status().isUnauthorized());

        // 4. Create analysis as User A
        String jdBody = objectMapper.writeValueAsString(new JobDescriptionDtos.AnalyzeJobDescriptionRequest(
                "Junior Java Engineer at BluePeak Systems. Required: Java, SQL, REST APIs, Git and unit testing.",
                javaInternId));
        String createdJson = mockMvc.perform(post("/api/job-analyses")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jdBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobTitle").exists())
                .andExpect(jsonPath("$.comparisons").isArray())
                .andReturn().getResponse().getContentAsString();

        Long analysisId = objectMapper.readTree(createdJson).get("id").asLong();

        // User B sees empty list and gets 404 on User A's record (read & delete)
        mockMvc.perform(get("/api/job-analyses")
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/job-analyses/" + analysisId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/job-analyses/" + analysisId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        // User A owns the analysis and can delete it cleanly
        mockMvc.perform(get("/api/job-analyses/" + analysisId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(analysisId));

        mockMvc.perform(delete("/api/job-analyses/" + analysisId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/job-analyses")
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    private void submitCorrectAnswer(Long attemptId, AssessmentDtos.QuestionView q) {
        String ans = switch (q.title()) {
            case "String Pool & Reference Equality", "Runtime Polymorphism Dispatch", "Collection Operations Time Complexity" -> "B";
            case "WHERE vs HAVING in SQL" -> "A";
            case "Fix Array Loop & Integer Division Bug" ->
                    "public double average(int[] marks) { int sum = 0; for (int i = 0; i < marks.length; i++) { sum += marks[i]; } return (double) sum / marks.length; }";
            case "Count Vowels Safely" ->
                    "public int countVowels(String text) { if (text == null || text.isEmpty()) return 0; String s = text.toLowerCase(); int count = 0; for (int i = 0; i < s.length(); i++) { char ch = s.charAt(i); if (ch=='a'||ch=='e'||ch=='i'||ch=='o'||ch=='u') count++; } return count; }";
            default -> "B";
        };
        assessmentService.submitAnswer(userAId, attemptId, new AssessmentDtos.SubmitAnswerRequest(q.id(), ans));
    }
}
