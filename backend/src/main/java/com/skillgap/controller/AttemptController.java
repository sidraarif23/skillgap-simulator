package com.skillgap.controller;

import com.skillgap.dto.AssessmentDtos;
import com.skillgap.dto.ReportDtos;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.AssessmentService;
import com.skillgap.service.ReportAndProgressService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/attempts")
public class AttemptController {

    private final AssessmentService assessmentService;
    private final ReportAndProgressService reportAndProgressService;

    public AttemptController(AssessmentService assessmentService,
                             ReportAndProgressService reportAndProgressService) {
        this.assessmentService = assessmentService;
        this.reportAndProgressService = reportAndProgressService;
    }

    @PostMapping
    public ResponseEntity<AssessmentDtos.AttemptDetailResponse> startAttempt(
            HttpServletRequest request,
            @Valid @RequestBody AssessmentDtos.StartAttemptRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assessmentService.startAttempt(userId, body.roleId()));
    }

    @GetMapping("/{attemptId}")
    public ResponseEntity<AssessmentDtos.AttemptDetailResponse> getAttempt(
            HttpServletRequest request,
            @PathVariable Long attemptId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(assessmentService.getAttempt(userId, attemptId));
    }

    @PostMapping("/{attemptId}/submit")
    public ResponseEntity<AssessmentDtos.SubmitAnswerResponse> submitAnswer(
            HttpServletRequest request,
            @PathVariable Long attemptId,
            @Valid @RequestBody AssessmentDtos.SubmitAnswerRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(assessmentService.submitAnswer(userId, attemptId, body));
    }

    @PostMapping("/{attemptId}/complete")
    public ResponseEntity<ReportDtos.AttemptReportResponse> completeAttempt(
            HttpServletRequest request,
            @PathVariable Long attemptId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(assessmentService.completeAttempt(userId, attemptId));
    }

    @GetMapping("/{attemptId}/report")
    public ResponseEntity<ReportDtos.AttemptReportResponse> getReport(
            HttpServletRequest request,
            @PathVariable Long attemptId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(reportAndProgressService.getAttemptReport(userId, attemptId));
    }
}
