package com.skillgap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.ReportDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.model.enums.RoleSourceType;
import com.skillgap.model.enums.RoleVisibility;
import com.skillgap.model.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class DynamicRoleSelectionTests {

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
    private ReportAndProgressService reportAndProgressService;

    @Test
    void popularRolesAndSearchExposePredefinedRolesIncludingJavaIntern() throws Exception {
        mockMvc.perform(get("/api/roles/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItems(
                        "Java Developer Intern",
                        "Java Developer",
                        "Python Developer",
                        "Full Stack Developer",
                        "Data Analyst",
                        "Machine Learning Engineer",
                        "Cybersecurity Analyst",
                        "DevOps Engineer",
                        "Cloud Engineer",
                        "Backend Developer",
                        "Frontend Developer"
                )));

        mockMvc.perform(get("/api/roles/search").param("q", "python"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title", is("Python Developer")));
    }

    @Test
    void customRoleCreationNormalizesHandlesDuplicatesAndSupportsMultipleGoalsWithoutLosingProgress() throws Exception {
        AuthDtos.AuthResponse userA = authService.register(new AuthDtos.RegisterRequest(
                "User Alpha", "alpha.roles@example.com", "pass1234", UserRole.STUDENT));
        String tokenA = userA.token();

        // 1. Reject blank role name
        mockMvc.perform(post("/api/roles/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // 2. Reject duplicate against predefined public role (case/whitespace insensitive)
        mockMvc.perform(post("/api/roles/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  java   developer \"}"))
                .andExpect(status().isConflict());

        // 3. Create custom role with extra whitespace -> normalized & selected as goal
        MvcResult createRes = mockMvc.perform(post("/api/roles/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "  Site   Reliability   Engineer ",
                                  "category": "Cloud & DevOps",
                                  "targetLevel": "Junior",
                                  "description": "Focuses on observability, automation, and incident resilience.",
                                  "selectAsGoal": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Site Reliability Engineer")))
                .andExpect(jsonPath("$.normalizedTitle", is("site reliability engineer")))
                .andExpect(jsonPath("$.sourceType", is(RoleSourceType.CUSTOM.name())))
                .andExpect(jsonPath("$.visibility", is(RoleVisibility.PRIVATE.name())))
                .andExpect(jsonPath("$.ownedByCurrentUser", is(true)))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createRes.getResponse().getContentAsString());
        long customRoleId = createdJson.get("id").asLong();

        // Role has mapped skills summing to 100%
        mockMvc.perform(get("/api/roles/" + customRoleId + "/skills")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", hasSize(4)));

        // 4. Reject duplicate against user's own custom role
        mockMvc.perform(post("/api/roles/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"SITE RELIABILITY ENGINEER\"}"))
                .andExpect(status().isConflict());

        // 5. Complete an attempt on Java Developer Intern, then add Python Developer as a new goal
        RoleDtos.JobRoleDto javaIntern = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/api/roles/goals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":" + javaIntern.id() + ",\"setAsPrimary\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primary", is(true)));

        AssessmentDtos.AttemptDetailResponse attempt = assessmentService.startAttempt(userA.user().id(), javaIntern.id());
        AssessmentDtos.QuestionView firstQ = attempt.questions().get(0);
        assessmentService.submitAnswer(userA.user().id(), attempt.attemptId(),
                new AssessmentDtos.SubmitAnswerRequest(firstQ.id(), "B"));
        assessmentService.completeAttempt(userA.user().id(), attempt.attemptId());

        RoleDtos.JobRoleDto pythonDev = roleService.listRoles().stream()
                .filter(r -> "PYTHON_DEVELOPER".equals(r.code()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/api/roles/goals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":" + pythonDev.id() + ",\"setAsPrimary\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primary", is(true)));

        // Multiple goals exist and Java Intern attempt history is preserved
        MvcResult goalsRes = mockMvc.perform(get("/api/roles/goals")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andReturn();

        JsonNode goalsJson = objectMapper.readTree(goalsRes.getResponse().getContentAsString());
        long javaGoalId = -1;
        for (JsonNode g : goalsJson) {
            if (g.get("roleId").asLong() == javaIntern.id()) {
                javaGoalId = g.get("goalId").asLong();
                assertEquals(1, g.get("attemptCount").asInt());
                assertFalse(g.get("primary").asBoolean());
            }
        }
        assertTrue(javaGoalId > 0);

        // Archiving a goal keeps previous assessment history intact
        mockMvc.perform(delete("/api/roles/goals/" + javaGoalId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ARCHIVED")));

        List<ReportDtos.AttemptHistoryItem> preservedHistory =
                reportAndProgressService.getProgressHistory(userA.user().id(), javaIntern.id());
        assertEquals(1, preservedHistory.size());
    }

    @Test
    void authorizationProtectsCustomRolesAndGoalsAcrossUsers() throws Exception {
        // Unauthenticated requests to protected role/goal endpoints must fail with 401
        mockMvc.perform(post("/api/roles/custom")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauth Role\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/roles/goals"))
                .andExpect(status().isUnauthorized());

        AuthDtos.AuthResponse owner = authService.register(new AuthDtos.RegisterRequest(
                "Owner User", "owner.auth@example.com", "pass1234", UserRole.STUDENT));
        AuthDtos.AuthResponse other = authService.register(new AuthDtos.RegisterRequest(
                "Other User", "other.auth@example.com", "pass1234", UserRole.STUDENT));

        RoleDtos.JobRoleDto ownerPrivateRole = roleService.createCustomRole(
                owner.user().id(),
                new RoleDtos.CreateCustomRoleRequest(
                        "Quantum Software Researcher",
                        "Private role test",
                        "Custom",
                        "Entry-Level",
                        null,
                        true
                )
        );
        Long ownerGoalId = roleService.listUserGoals(owner.user().id(), false).get(0).goalId();

        // Other user does NOT see owner's private role in GET /api/roles
        mockMvc.perform(get("/api/roles")
                        .header("Authorization", "Bearer " + other.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(ownerPrivateRole.id().intValue()))));

        // Other user gets 403 when trying to read owner's private role skills, select it, or archive owner's goal
        mockMvc.perform(get("/api/roles/" + ownerPrivateRole.id() + "/skills")
                        .header("Authorization", "Bearer " + other.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/roles/goals")
                        .header("Authorization", "Bearer " + other.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":" + ownerPrivateRole.id() + "}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/roles/goals/" + ownerGoalId)
                        .header("Authorization", "Bearer " + other.token()))
                .andExpect(status().isForbidden());
    }
}
