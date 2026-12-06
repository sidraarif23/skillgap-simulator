package com.skillgap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.ProfileDtos;
import com.skillgap.model.enums.AccomplishmentCategory;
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
class ProfileServiceAndControllerTests {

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
    private ProfileService profileService;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    private String userAToken;
    private Long userAId;
    private String userAEmail;
    private String userBToken;
    private Long javaInternId;
    private Long secondRoleId;

    @BeforeEach
    void setup() {
        when(aiClient.isConfigured()).thenReturn(false);

        String suffixA = UUID.randomUUID().toString().substring(0, 8);
        this.userAEmail = "profile.a." + suffixA + "@skillgap.edu";
        AuthDtos.AuthResponse authA = authService.register(
                new AuthDtos.RegisterRequest("Profile User A", userAEmail, "password123", UserRole.STUDENT));
        this.userAToken = authA.token();
        this.userAId = authA.user().id();

        String suffixB = UUID.randomUUID().toString().substring(0, 8);
        AuthDtos.AuthResponse authB = authService.register(
                new AuthDtos.RegisterRequest("Profile User B", "profile.b." + suffixB + "@skillgap.edu", "password123", UserRole.STUDENT));
        this.userBToken = authB.token();

        var roles = roleService.listRoles();
        this.javaInternId = roles.stream().filter(r -> "JAVA_INTERN".equals(r.code())).findFirst().orElseThrow().id();
        this.secondRoleId = roles.stream().filter(r -> !"JAVA_INTERN".equals(r.code())).findFirst().orElseThrow().id();
    }

    @Test
    void addsPlatformAchievementsOnlyWhenEntireSkillIsAchievedAndPreservesHistoryOnGoalSwitch() throws Exception {
        // Brand new user starts with 0 timeline entries (no fake data)
        ProfileDtos.ProfileResponse initial = profileService.getProfile(userAId);
        assertEquals(userAEmail, initial.profile().email());
        assertTrue(initial.timeline().isEmpty());

        // Attempt #1: user completes assessment with wrong answers -> 0 skills achieve DEMONSTRATED
        // Summary counts the completed assessment, but NO achievement card is added to timeline!
        AssessmentDtos.AttemptDetailResponse failedAtt = assessmentService.startAttempt(userAId, javaInternId);
        for (AssessmentDtos.QuestionView q : failedAtt.questions()) {
            assessmentService.submitAnswer(userAId, failedAtt.attemptId(), new AssessmentDtos.SubmitAnswerRequest(q.id(), "wrong"));
        }
        assessmentService.completeAttempt(userAId, failedAtt.attemptId());

        ProfileDtos.ProfileResponse afterFail = profileService.getProfile(userAId);
        assertEquals(1, afterFail.summary().completedAssessments());
        assertTrue(afterFail.timeline().isEmpty(),
                "Finishing an assessment without mastering an entire skill must NOT create an achievement.");

        // Attempt #2: user achieves the ENTIRE 'Java Fundamentals' skill (100% -> DEMONSTRATED)
        AssessmentDtos.AttemptDetailResponse att2 = assessmentService.startAttempt(userAId, javaInternId);
        for (AssessmentDtos.QuestionView q : att2.questions()) {
            if ("Java Fundamentals".equals(q.skillName())) {
                submitCorrectJavaFundamental(att2.attemptId(), q);
            }
        }
        assessmentService.completeAttempt(userAId, att2.attemptId());

        // Update profile name, photo, and switch career goal -> Java Fundamentals skill achievement persists!
        String updateBody = objectMapper.writeValueAsString(new ProfileDtos.UpdateProfileRequest(
                "Updated Learner Name",
                "https://example.com/avatar.png",
                secondRoleId
        ));
        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.fullName").value("Updated Learner Name"))
                .andExpect(jsonPath("$.profile.email").value(userAEmail))
                .andExpect(jsonPath("$.profile.profilePhotoUrl").value("https://example.com/avatar.png"))
                .andExpect(jsonPath("$.profile.primaryRoleId").value(secondRoleId))
                .andExpect(jsonPath("$.summary.completedAssessments").value(2))
                .andExpect(jsonPath("$.timeline", hasSize(1)))
                .andExpect(jsonPath("$.timeline[0].source").value("PLATFORM"))
                .andExpect(jsonPath("$.timeline[0].title").value("Skill Achieved: Java Fundamentals"))
                .andExpect(jsonPath("$.timeline[0].editable").value(false));

        // Reject unsafe photo URI (XSS/script guard)
        String unsafeBody = objectMapper.writeValueAsString(new ProfileDtos.UpdateProfileRequest(
                "Updated Learner Name",
                "javascript:alert(1)",
                secondRoleId
        ));
        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unsafeBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void supportsExternalCoursesOptionalCertificatesCrudAndUserIsolation() throws Exception {
        mockMvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());

        // Reject unsafe HTML data URI certificate
        String badCertReq = objectMapper.writeValueAsString(new ProfileDtos.UpsertAccomplishmentRequest(
                "External Spring Course",
                AccomplishmentCategory.COMPLETED_COURSE,
                "Completed backend REST modules.",
                "2025-02-10",
                List.of("Spring Boot"),
                "Completed",
                "https://example.com/course",
                "data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==",
                false
        ));
        mockMvc.perform(post("/api/profile/accomplishments")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badCertReq))
                .andExpect(status().isBadRequest());

        // External course WITH attached PDF certificate
        String courseWithCertReq = objectMapper.writeValueAsString(new ProfileDtos.UpsertAccomplishmentRequest(
                "Spring Boot & PostgreSQL Microservices",
                AccomplishmentCategory.COMPLETED_COURSE,
                "Completed external course covering Spring Data JPA, migrations, and REST testing.",
                "2024-03",
                List.of("Spring Boot", "PostgreSQL"),
                "Completed",
                "https://example.com/spring-course",
                "data:application/pdf;base64,JVBERi0xLjQK",
                false
        ));
        String courseRes = mockMvc.perform(post("/api/profile/accomplishments")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseWithCertReq))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("USER"))
                .andExpect(jsonPath("$.category").value("COMPLETED_COURSE"))
                .andExpect(jsonPath("$.certificateUrl", startsWith("data:application/pdf;base64,")))
                .andReturn().getResponse().getContentAsString();
        Long olderId = objectMapper.readTree(courseRes).get("accomplishmentId").asLong();

        // Accomplishment WITHOUT certificate (optional certificate omitted)
        String newerReq = objectMapper.writeValueAsString(new ProfileDtos.UpsertAccomplishmentRequest(
                "University Cloud Workshop",
                AccomplishmentCategory.COMPLETED_PROJECT,
                "Built and deployed containerized sample microservice.",
                "2025-05-15",
                List.of("Docker", "Java"),
                "Top 10",
                null,
                null,
                true
        ));
        mockMvc.perform(post("/api/profile/accomplishments")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newerReq))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificateUrl").value(nullValue()));

        // Chronological sorting: 2025-05-15 first, 2024-03-01 second
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeline", hasSize(2)))
                .andExpect(jsonPath("$.timeline[0].title").value("University Cloud Workshop"))
                .andExpect(jsonPath("$.timeline[0].highlighted").value(true))
                .andExpect(jsonPath("$.timeline[1].title").value("Spring Boot & PostgreSQL Microservices"))
                .andExpect(jsonPath("$.timeline[1].certificateUrl", startsWith("data:application/pdf;base64,")));

        // Edit and attach https:// certificate link instead
        String editReq = objectMapper.writeValueAsString(new ProfileDtos.UpsertAccomplishmentRequest(
                "Spring Boot & PostgreSQL Course (Verified)",
                AccomplishmentCategory.COMPLETED_COURSE,
                "Updated course summary with verified certificate link.",
                "2024-03-18",
                List.of("Java", "SQL"),
                "Certified",
                "https://example.com/course",
                "https://example.com/verify-certificate",
                true
        ));
        mockMvc.perform(put("/api/profile/accomplishments/" + olderId)
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certificateUrl").value("https://example.com/verify-certificate"));

        // User B isolation check
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeline", hasSize(0)));

        mockMvc.perform(delete("/api/profile/accomplishments/" + olderId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/profile/accomplishments/" + olderId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNoContent());
    }

    private void submitCorrectJavaFundamental(Long attemptId, AssessmentDtos.QuestionView q) {
        String ans = switch (q.title()) {
            case "String Pool & Reference Equality" -> "B";
            case "Fix Array Loop & Integer Division Bug" ->
                    "public double average(int[] marks) { int sum = 0; for (int i = 0; i < marks.length; i++) { sum += marks[i]; } return (double) sum / marks.length; }";
            case "Count Vowels Safely" ->
                    "public int countVowels(String text) { if (text == null || text.isEmpty()) return 0; String s = text.toLowerCase(); int count = 0; for (int i = 0; i < s.length(); i++) { char ch = s.charAt(i); if (ch=='a'||ch=='e'||ch=='i'||ch=='o'||ch=='u') count++; } return count; }";
            default -> "B";
        };
        assessmentService.submitAnswer(userAId, attemptId, new AssessmentDtos.SubmitAnswerRequest(q.id(), ans));
    }
}
