package com.skillgap.controller;

import com.skillgap.dto.JobDescriptionDtos;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.JobDescriptionAnalyzerService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/job-analyses")
public class JobDescriptionController {

    private final JobDescriptionAnalyzerService analyzerService;

    public JobDescriptionController(JobDescriptionAnalyzerService analyzerService) {
        this.analyzerService = analyzerService;
    }

    @PostMapping
    public ResponseEntity<JobDescriptionDtos.JobDescriptionAnalysisResponse> analyze(
            HttpServletRequest request,
            @Valid @RequestBody JobDescriptionDtos.AnalyzeJobDescriptionRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(analyzerService.analyzeJobDescription(userId, body));
    }

    @GetMapping
    public ResponseEntity<List<JobDescriptionDtos.JobAnalysisSummaryDto>> list(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(analyzerService.listAnalyses(userId));
    }

    @GetMapping("/{analysisId}")
    public ResponseEntity<JobDescriptionDtos.JobDescriptionAnalysisResponse> getOne(
            HttpServletRequest request,
            @PathVariable Long analysisId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(analyzerService.getAnalysis(userId, analysisId));
    }

    @DeleteMapping("/{analysisId}")
    public ResponseEntity<Void> delete(
            HttpServletRequest request,
            @PathVariable Long analysisId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        analyzerService.deleteAnalysis(userId, analysisId);
        return ResponseEntity.noContent().build();
    }
}
