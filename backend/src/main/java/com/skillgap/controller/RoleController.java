package com.skillgap.controller;

import com.skillgap.ai.AiRoleAnalysisService;
import com.skillgap.ai.AssessmentGenerationService;
import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.RoleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService roleService;
    private final AiRoleAnalysisService aiRoleAnalysisService;
    private final AssessmentGenerationService assessmentGenerationService;

    public RoleController(RoleService roleService,
                          AiRoleAnalysisService aiRoleAnalysisService,
                          AssessmentGenerationService assessmentGenerationService) {
        this.roleService = roleService;
        this.aiRoleAnalysisService = aiRoleAnalysisService;
        this.assessmentGenerationService = assessmentGenerationService;
    }

    @GetMapping
    public ResponseEntity<List<RoleDtos.JobRoleDto>> listRoles(
            HttpServletRequest request,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "false") boolean popularOnly) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.listRoles(userId, query, popularOnly));
    }

    @GetMapping("/popular")
    public ResponseEntity<List<RoleDtos.JobRoleDto>> listPopularRoles() {
        return ResponseEntity.ok(roleService.listPopularRoles());
    }

    @GetMapping("/search")
    public ResponseEntity<List<RoleDtos.JobRoleDto>> searchRoles(
            HttpServletRequest request,
            @RequestParam(name = "q", required = false) String query) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.listRoles(userId, query, false));
    }

    @GetMapping("/skills/catalog")
    public ResponseEntity<List<RoleDtos.SkillCatalogDto>> listSkillCatalog() {
        return ResponseEntity.ok(roleService.listAvailableSkills());
    }

    @GetMapping("/{roleId}/skills")
    public ResponseEntity<RoleDtos.RoleSkillMapDto> getRoleSkillMap(
            HttpServletRequest request,
            @PathVariable Long roleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.getRoleSkillMap(roleId, userId));
    }

    @PostMapping("/analyze")
    public ResponseEntity<RoleDtos.RoleAnalysisResponse> analyzeRole(
            HttpServletRequest request,
            @Valid @RequestBody RoleDtos.AnalyzeRoleRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(aiRoleAnalysisService.analyzeRole(userId, body));
    }

    @PostMapping("/{roleId}/apply-analysis")
    public ResponseEntity<RoleDtos.RoleSkillMapDto> applyAnalyzedSkillMap(
            HttpServletRequest request,
            @PathVariable Long roleId,
            @Valid @RequestBody RoleDtos.CreateCustomRoleRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.applyAnalyzedSkillMap(userId, roleId, body));
    }

    @PostMapping("/custom")
    public ResponseEntity<RoleDtos.JobRoleDto> createCustomRole(
            HttpServletRequest request,
            @Valid @RequestBody RoleDtos.CreateCustomRoleRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.status(HttpStatus.CREATED).body(roleService.createCustomRole(userId, body));
    }

    @PostMapping("/goals")
    public ResponseEntity<RoleDtos.UserRoleGoalDto> selectCareerGoal(
            HttpServletRequest request,
            @Valid @RequestBody RoleDtos.SelectGoalRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.selectGoal(userId, body));
    }

    @GetMapping("/goals")
    public ResponseEntity<List<RoleDtos.UserRoleGoalDto>> listUserGoals(
            HttpServletRequest request,
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.listUserGoals(userId, includeArchived));
    }

    @DeleteMapping("/goals/{goalId}")
    public ResponseEntity<RoleDtos.UserRoleGoalDto> archiveGoal(
            HttpServletRequest request,
            @PathVariable Long goalId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roleService.archiveGoal(userId, goalId));
    }

    @GetMapping("/{roleId}/assessment/status")
    public ResponseEntity<AssessmentDtos.AssessmentStatusResponse> getAssessmentStatus(
            HttpServletRequest request,
            @PathVariable Long roleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(assessmentGenerationService.getAssessmentStatus(roleId, userId));
    }

    @PostMapping("/{roleId}/assessment/generate")
    public ResponseEntity<AssessmentDtos.AssessmentStatusResponse> generateAssessment(
            HttpServletRequest request,
            @PathVariable Long roleId,
            @RequestBody(required = false) AssessmentDtos.GenerateAssessmentRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(assessmentGenerationService.generateAssessmentForRole(roleId, userId, body));
    }
}
