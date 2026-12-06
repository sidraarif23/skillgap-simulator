package com.skillgap.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.dto.AuthDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.model.enums.SkillCategory;
import com.skillgap.model.enums.SkillImportance;
import com.skillgap.model.enums.UserRole;
import com.skillgap.service.AuthService;
import com.skillgap.service.RoleService;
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

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AiRoleAnalysisTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private RoleAnalysisValidator validator;

    @MockitoBean
    private AiRoleAnalysisClient aiClient;

    @BeforeEach
    void setupClientDefaults() {
        reset(aiClient);
        when(aiClient.getProviderName()).thenReturn("gemini");
        when(aiClient.getModelName()).thenReturn("gemini-2.5-flash");
    }

    @Test
    void validatorRejectsMalformedJsonAndDeduplicatesAndNormalizesWeightsTo100() {
        assertThrows(IllegalArgumentException.class, () ->
                validator.parseAndValidateRawJson("not valid json", "Data Scientist"));

        assertThrows(IllegalArgumentException.class, () ->
                validator.parseAndValidateRawJson("""
                        {
                          "roleName": "Data Scientist",
                          "description": "Analyzes complex data.",
                          "skills": [
                            {"name": "Python", "category": "TECHNICAL", "description": "Coding in Python", "weight": 50, "importance": "HIGH"}
                          ]
                        }
                        """, "Data Scientist"));

        assertThrows(IllegalArgumentException.class, () ->
                validator.parseAndValidateRawJson("""
                        {
                          "roleName": "Data Scientist",
                          "description": "Analyzes complex data.",
                          "skills": [
                            {"name": "Python", "category": "INVALID_CAT", "description": "Coding", "weight": 20, "importance": "HIGH"},
                            {"name": "SQL", "category": "SUPPORTING", "description": "Queries", "weight": 20, "importance": "HIGH"},
                            {"name": "Stats", "category": "FOUNDATIONAL", "description": "Math", "weight": 20, "importance": "HIGH"},
                            {"name": "ML", "category": "TECHNICAL", "description": "Models", "weight": 20, "importance": "HIGH"},
                            {"name": "Git", "category": "SUPPORTING", "description": "Version control", "weight": 20, "importance": "LOW"}
                          ]
                        }
                        """, "Data Scientist"));

        // Duplicate skills + weights summing to 135 -> deduplicated and normalized to 100.00
        RoleAnalysisValidator.ValidatedRoleAnalysis valid = validator.parseAndValidateRawJson("""
                {
                  "roleName": "Data Engineer",
                  "description": "Builds reliable batch and streaming data pipelines.",
                  "skills": [
                    {"name": "Python", "category": "TECHNICAL", "description": "Scripting ETL pipelines", "weight": 30, "importance": "HIGH", "whyItMatters": "Core ETL language."},
                    {"name": "  python  ", "category": "TECHNICAL", "description": "Duplicate entry", "weight": 15, "importance": "MEDIUM"},
                    {"name": "SQL", "category": "TECHNICAL", "description": "Analytical SQL queries", "weight": 25, "importance": "HIGH", "whyItMatters": "Warehouse transformations."},
                    {"name": "Data Modeling", "category": "FOUNDATIONAL", "description": "Star schema and normalization", "weight": 25, "importance": "HIGH", "whyItMatters": "Prevents pipeline rework."},
                    {"name": "Apache Spark", "category": "TECHNICAL", "description": "Distributed data processing", "weight": 20, "importance": "MEDIUM", "whyItMatters": "Handles large datasets."},
                    {"name": "CI/CD & Git", "category": "SUPPORTING", "description": "Automated pipeline tests", "weight": 20, "importance": "LOW", "whyItMatters": "Maintains deployment quality."}
                  ]
                }
                """, "Data Engineer");

        assertEquals(5, valid.skills().size());
        BigDecimal sum = valid.skills().stream()
                .map(RoleDtos.AnalyzedSkillItem::weight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, BigDecimal.valueOf(100.00).compareTo(sum));
    }

    @Test
    void analyzeRoleRetriesInvalidResponseCachesResultAndPersistsApprovedSkillMap() throws Exception {
        AuthDtos.AuthResponse user = authService.register(new AuthDtos.RegisterRequest(
                "AI Role Tester", "ai.tester@example.com", "pass1234", UserRole.STUDENT));
        String token = user.token();

        String mlJson = """
                {
                  "roleName": "Machine Learning Engineer",
                  "category": "Data & AI",
                  "description": "Develops, evaluates, and deploys machine learning models in production.",
                  "skills": [
                    {"name": "Python Programming", "category": "TECHNICAL", "description": "Writing Python programs for data processing and ML.", "weight": 20, "importance": "HIGH", "whyItMatters": "Primary implementation language for ML workflows."},
                    {"name": "Statistics", "category": "FOUNDATIONAL", "description": "Understanding probability and statistical concepts.", "weight": 15, "importance": "HIGH", "whyItMatters": "Underpins model assumptions and evaluation."},
                    {"name": "Machine Learning Algorithms", "category": "TECHNICAL", "description": "Understanding supervised and unsupervised algorithms.", "weight": 25, "importance": "HIGH", "whyItMatters": "Enables choosing the right modeling approach."},
                    {"name": "Data Preprocessing", "category": "TECHNICAL", "description": "Cleaning and transforming datasets.", "weight": 15, "importance": "MEDIUM", "whyItMatters": "Clean features directly drive model quality."},
                    {"name": "Model Evaluation", "category": "TECHNICAL", "description": "Evaluating model performance using suitable metrics.", "weight": 15, "importance": "HIGH", "whyItMatters": "Prevents deploying unreliable models."},
                    {"name": "SQL", "category": "SUPPORTING", "description": "Retrieving and managing structured data.", "weight": 10, "importance": "MEDIUM", "whyItMatters": "Essential for pulling training datasets."}
                  ]
                }
                """;

        when(aiClient.isConfigured()).thenReturn(true);
        // Attempt 1 returns invalid JSON -> retry Attempt 2 succeeds
        when(aiClient.requestStructuredRoleAnalysis(anyString(), anyString()))
                .thenReturn("{invalid-json")
                .thenReturn(mlJson);

        // Analyze multiple roles: 1) Machine Learning Engineer (retried & cached)
        MvcResult mlRes = mockMvc.perform(post("/api/roles/analyze")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\":\"Machine Learning Engineer\",\"targetLevel\":\"Entry-Level\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleName", is("Machine Learning Engineer")))
                .andExpect(jsonPath("$.analysisSource", is("AI_LIVE")))
                .andExpect(jsonPath("$.fromCache", is(false)))
                .andExpect(jsonPath("$.skills", hasSize(6)))
                .andExpect(jsonPath("$.skills[*].category", hasItems("TECHNICAL", "FOUNDATIONAL", "SUPPORTING")))
                .andReturn();

        verify(aiClient, times(2)).requestStructuredRoleAnalysis(anyString(), anyString());

        // Second call hits PostgreSQL cache instead of invoking LLM again
        mockMvc.perform(post("/api/roles/analyze")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\":\"machine learning engineer\",\"targetLevel\":\"Entry-Level\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisSource", is("AI_CACHE")))
                .andExpect(jsonPath("$.fromCache", is(true)))
                .andExpect(jsonPath("$.skills", hasSize(6)));

        verify(aiClient, times(2)).requestStructuredRoleAnalysis(anyString(), anyString());

        // Approve & apply reviewed skill map onto the predefined Machine Learning Engineer role
        JsonNode mlJsonNode = objectMapper.readTree(mlRes.getResponse().getContentAsString());
        long existingRoleId = mlJsonNode.get("existingRoleId").asLong();
        assertTrue(existingRoleId > 0);

        String approvePayload = objectMapper.writeValueAsString(new RoleDtos.CreateCustomRoleRequest(
                mlJsonNode.get("roleName").asText(),
                mlJsonNode.get("description").asText(),
                mlJsonNode.get("category").asText(),
                "Entry-Level",
                null,
                objectMapper.convertValue(
                        mlJsonNode.get("skills"),
                        objectMapper.getTypeFactory().constructCollectionType(java.util.List.class, RoleDtos.AnalyzedSkillItem.class)
                ),
                "AI_LIVE",
                true
        ));

        mockMvc.perform(post("/api/roles/" + existingRoleId + "/apply-analysis")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(approvePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", hasSize(6)))
                .andExpect(jsonPath("$.skills[0].rationale", not(blankOrNullString())));

        // Analyze a brand new custom role & save it in PostgreSQL
        when(aiClient.requestStructuredRoleAnalysis(anyString(), anyString()))
                .thenReturn("""
                        {
                          "roleName": "Robotics Software Engineer",
                          "category": "Custom",
                          "description": "Develops autonomous navigation and embedded control software.",
                          "skills": [
                            {"name": "C++ Programming", "category": "TECHNICAL", "description": "Real-time systems programming in C++.", "weight": 25, "importance": "HIGH", "whyItMatters": "Required for low-latency robot control."},
                            {"name": "Linear Algebra", "category": "FOUNDATIONAL", "description": "Matrices, transforms, and kinematics math.", "weight": 20, "importance": "HIGH", "whyItMatters": "Used in pose estimation and motion planning."},
                            {"name": "ROS 2", "category": "TECHNICAL", "description": "Robot middleware nodes, topics, and services.", "weight": 20, "importance": "HIGH", "whyItMatters": "Standard robotics communication framework."},
                            {"name": "Control Theory", "category": "FOUNDATIONAL", "description": "PID loops and state estimation.", "weight": 20, "importance": "MEDIUM", "whyItMatters": "Stabilizes actuator trajectories."},
                            {"name": "Linux & Debugging", "category": "SUPPORTING", "description": "Embedded Linux diagnostics and profiling.", "weight": 15, "importance": "MEDIUM", "whyItMatters": "Essential for field debugging."}
                          ]
                        }
                        """);

        MvcResult roboticsRes = mockMvc.perform(post("/api/roles/analyze")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\":\"Robotics Software Engineer\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyPersisted", is(false)))
                .andExpect(jsonPath("$.skills", hasSize(5)))
                .andReturn();

        JsonNode roboticsNode = objectMapper.readTree(roboticsRes.getResponse().getContentAsString());
        String customCreatePayload = objectMapper.writeValueAsString(new RoleDtos.CreateCustomRoleRequest(
                roboticsNode.get("roleName").asText(),
                roboticsNode.get("description").asText(),
                roboticsNode.get("category").asText(),
                "Entry-Level",
                null,
                objectMapper.convertValue(
                        roboticsNode.get("skills"),
                        objectMapper.getTypeFactory().constructCollectionType(java.util.List.class, RoleDtos.AnalyzedSkillItem.class)
                ),
                "AI_LIVE",
                true
        ));

        mockMvc.perform(post("/api/roles/custom")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customCreatePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Robotics Software Engineer")));
    }

    @Test
    void appRemainsFunctionalWhenAiProviderIsUnavailableAndProtectsJavaIntern() throws Exception {
        AuthDtos.AuthResponse user = authService.register(new AuthDtos.RegisterRequest(
                "Fallback User", "fallback.ai@example.com", "pass1234", UserRole.STUDENT));
        String token = user.token();

        // Simulate AI provider unavailable / throwing network timeout
        when(aiClient.isConfigured()).thenReturn(true);
        when(aiClient.requestStructuredRoleAnalysis(anyString(), anyString()))
                .thenThrow(new RuntimeException("Simulated provider outage"));

        mockMvc.perform(post("/api/roles/analyze")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\":\"Platform Reliability Engineer\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisSource", is("FALLBACK")))
                .andExpect(jsonPath("$.skills", hasSize(greaterThanOrEqualTo(5))));

        // Java Developer Intern remains protected and retains its original 4 skills
        RoleDtos.JobRoleDto javaIntern = roleService.listRoles().stream()
                .filter(r -> "JAVA_INTERN".equals(r.code()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/api/roles/analyze")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\":\"Java Developer Intern\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisSource", is("PERSISTED_PREDEFINED")))
                .andExpect(jsonPath("$.skills", hasSize(4)));

        mockMvc.perform(post("/api/roles/" + javaIntern.id() + "/apply-analysis")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Java Developer Intern",
                                  "analyzedSkills": [
                                    {"name": "New Skill", "category": "TECHNICAL", "description": "Desc", "weight": 100, "importance": "HIGH"}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        RoleDtos.RoleSkillMapDto internMap = roleService.getRoleSkillMap(javaIntern.id());
        assertEquals(4, internMap.skills().size());
        assertEquals(SkillCategory.TECHNICAL, internMap.skills().get(0).category());
        assertEquals(SkillImportance.HIGH, internMap.skills().get(0).importance());
    }
}
