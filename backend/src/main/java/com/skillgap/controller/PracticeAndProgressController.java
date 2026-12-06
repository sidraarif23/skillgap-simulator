package com.skillgap.controller;

import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.ReportDtos;
import com.skillgap.evaluation.SqlSandboxService;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.AdaptiveLearningService;
import com.skillgap.service.ReportAndProgressService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PracticeAndProgressController {

    private final ReportAndProgressService reportAndProgressService;
    private final SqlSandboxService sqlSandboxService;
    private final AdaptiveLearningService adaptiveLearningService;

    public PracticeAndProgressController(ReportAndProgressService reportAndProgressService,
                                         SqlSandboxService sqlSandboxService,
                                         AdaptiveLearningService adaptiveLearningService) {
        this.reportAndProgressService = reportAndProgressService;
        this.sqlSandboxService = sqlSandboxService;
        this.adaptiveLearningService = adaptiveLearningService;
    }

    @GetMapping("/practice/{skillId}")
    public ResponseEntity<List<AssessmentDtos.QuestionView>> getPracticeTasks(@PathVariable Long skillId) {
        return ResponseEntity.ok(reportAndProgressService.getPracticeTasksForSkill(skillId));
    }

    @PostMapping("/practice/recommendations/{recommendationId}/submit")
    public ResponseEntity<ReportDtos.PracticeSubmitResponse> submitPractice(
            HttpServletRequest request,
            @PathVariable Long recommendationId,
            @Valid @RequestBody ReportDtos.PracticeSubmitRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(
                reportAndProgressService.submitPracticeRecommendation(userId, recommendationId, body));
    }

    @GetMapping("/progress/history")
    public ResponseEntity<List<ReportDtos.AttemptHistoryItem>> getProgressHistory(
            HttpServletRequest request,
            @RequestParam(required = false) Long roleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(reportAndProgressService.getProgressHistory(userId, roleId));
    }

    @GetMapping("/progress/dashboard")
    public ResponseEntity<com.skillgap.dto.AdaptiveDtos.AdaptiveProgressDashboardDto> getProgressDashboard(
            HttpServletRequest request,
            @RequestParam(required = false) Long roleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(adaptiveLearningService.getProgressDashboard(userId, roleId));
    }

    @GetMapping("/sandbox/schema")
    public ResponseEntity<Map<String, Object>> getSqlSandboxSchema() {
        return ResponseEntity.ok(sqlSandboxService.getSchemaSummary());
    }
}
