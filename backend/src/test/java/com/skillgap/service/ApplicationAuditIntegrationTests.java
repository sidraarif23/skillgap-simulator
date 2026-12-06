package com.skillgap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.AiRoleAnalysisClient;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.JobDescriptionDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.evaluation.SqlSandboxService;
import com.skillgap.security.RateLimitFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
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
class ApplicationAuditIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SqlSandboxService sqlSandboxService;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    @BeforeEach
    void setup() {
        when(aiClient.isConfigured()).thenReturn(false);
    }

    @Test
    void enforcesAuthSecurityHeadersRateLimitingAndSqlSandboxHardening() throws Exception {
        // 1. Verify defensive security headers on /api/auth/config
        mockMvc.perform(get("/api/auth/config"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Cache-Control", "no-store"));

        // 2. Verify RateLimitFilter throttles excessive POST /api/auth/login attempts with 429
        RateLimitFilter filter = new RateLimitFilter(true, 2, 2, 1000);
        for (int i = 1; i <= 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
            req.setRemoteAddr("198.51.100.77");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            if (i <= 2) {
                assertEquals(200, res.getStatus());
            } else {
                assertEquals(429, res.getStatus());
                assertNotNull(res.getHeader("Retry-After"));
                assertTrue(res.getContentAsString().contains("Rate limit exceeded"));
            }
        }

        // 3. Verify SQL sandbox blocks dangerous H2 functions & non-SELECT while allowing read-only JOIN
        assertThrows(IllegalArgumentException.class,
                () -> sqlSandboxService.executeReadOnlySelect("SELECT * FROM CSVREAD('/etc/passwd')"));
        assertThrows(IllegalArgumentException.class,
                () -> sqlSandboxService.executeReadOnlySelect("SELECT FILE_READ('/etc/passwd', NULL)"));
        assertThrows(IllegalArgumentException.class,
                () -> sqlSandboxService.executeReadOnlySelect("SELECT 1; DROP TABLE employees"));
        assertThrows(IllegalArgumentException.class,
                () -> sqlSandboxService.executeReadOnlySelect("DELETE FROM employees"));

        SqlSandboxService.QueryTableResult safeResult = sqlSandboxService.executeReadOnlySelect(
                "SELECT e.name, d.name AS department_name FROM employees e JOIN departments d ON e.department_id = d.id WHERE e.salary > 70000 ORDER BY e.salary DESC");
        assertEquals(2, safeResult.columns().size());
        assertFalse(safeResult.rows().isEmpty());
    }

    @Test
    void fullEndToEndStudentJourneyWorksAcrossAllModulesTogether() throws Exception {
        String email = "e2e." + UUID.randomUUID().toString().substring(0, 8) + "@skillgap.edu";

        // 1. Register & verify /api/auth/me + login
        String regJson = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AuthDtos.RegisterRequest("E2E Student", email, "securePass99", com.skillgap.model.enums.UserRole.STUDENT))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token", not(blankOrNullString())))
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(regJson).get("token").asText();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        // 2. Analyze + create custom career role + generate assessment dynamically
        RoleDtos.CreateCustomRoleRequest customRoleReq = new RoleDtos.CreateCustomRoleRequest(
                "Cloud Backend Intern " + UUID.randomUUID().toString().substring(0, 5),
                "Builds backend REST services and SQL persistence.",
                "Backend",
                "Entry-Level / Intern",
                null,
                List.of(
                        new RoleDtos.AnalyzedSkillItem("Java Fundamentals", com.skillgap.model.enums.SkillCategory.TECHNICAL, "Core Java syntax and debugging", java.math.BigDecimal.valueOf(50), com.skillgap.model.enums.SkillImportance.HIGH, "Core backend language"),
                        new RoleDtos.AnalyzedSkillItem("SQL & Relational Queries", com.skillgap.model.enums.SkillCategory.TECHNICAL, "Relational queries and joins", java.math.BigDecimal.valueOf(50), com.skillgap.model.enums.SkillImportance.HIGH, "Core DB querying")
                ),
                "AI_REVIEWED",
                true
        );

        String roleJson = mockMvc.perform(post("/api/roles/custom")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customRoleReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long roleId = objectMapper.readTree(roleJson).get("id").asLong();

        mockMvc.perform(post("/api/roles/" + roleId + "/assessment/generate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\":\"INTERMEDIATE\",\"tasksPerSkill\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ready").value(true));

        // 3. Start attempt #1, answer first question correctly, complete attempt, verify report
        String attemptJson = mockMvc.perform(post("/api/attempts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":" + roleId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptNumber").value(1))
                .andReturn().getResponse().getContentAsString();

        JsonNode attemptNode = objectMapper.readTree(attemptJson);
        Long attemptId = attemptNode.get("attemptId").asLong();
        JsonNode firstQ = attemptNode.get("questions").get(0);

        mockMvc.perform(post("/api/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new com.skillgap.dto.AssessmentDtos.SubmitAnswerRequest(firstQ.get("id").asLong(), "B"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedback", not(blankOrNullString())));

        mockMvc.perform(post("/api/attempts/" + attemptId + "/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attemptNumber").value(1))
                .andExpect(jsonPath("$.skillProfile").isArray());

        // 4. Verify personalized roadmap generated, history exists, and progress dashboard loads
        String roadmapJson = mockMvc.perform(get("/api/roadmaps/current?roleId=" + roleId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules", hasSize(2)))
                .andReturn().getResponse().getContentAsString();

        Long firstModuleId = objectMapper.readTree(roadmapJson).get("modules").get(0).get("id").asLong();
        Long firstResId = objectMapper.readTree(roadmapJson).get("modules").get(0).get("resources").get(0).get("id").asLong();

        mockMvc.perform(post("/api/roadmaps/modules/" + firstModuleId + "/start")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/roadmaps/modules/" + firstModuleId + "/resources/" + firstResId + "/studied")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studied\":true,\"timeSpentSeconds\":25}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/progress/dashboard?roleId=" + roleId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentAttemptNumber").value(1));

        // 5. Analyze a real job description against verified evidence
        mockMvc.perform(post("/api/job-analyses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new JobDescriptionDtos.AnalyzeJobDescriptionRequest(
                                        "Cloud Backend Intern: Required Java, SQL, REST APIs, Git, unit testing.",
                                        roleId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequirements", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.calculationFormula", not(blankOrNullString())));
    }
}
