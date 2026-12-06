package com.skillgap.controller;

import com.skillgap.dto.AdaptiveDtos;
import com.skillgap.dto.RoadmapDtos;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.AdaptiveLearningService;
import com.skillgap.service.LearningRoadmapService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roadmaps")
public class RoadmapController {

    private final LearningRoadmapService roadmapService;
    private final AdaptiveLearningService adaptiveLearningService;

    public RoadmapController(LearningRoadmapService roadmapService,
                             AdaptiveLearningService adaptiveLearningService) {
        this.roadmapService = roadmapService;
        this.adaptiveLearningService = adaptiveLearningService;
    }

    @PostMapping("/adapt")
    public ResponseEntity<AdaptiveDtos.AdaptiveRoadmapResultDto> adaptRoadmap(
            HttpServletRequest request,
            @RequestBody(required = false) AdaptiveDtos.AdaptRoadmapRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(adaptiveLearningService.adaptRoadmap(userId, body));
    }

    @PostMapping("/generate")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> generateRoadmap(
            HttpServletRequest request,
            @RequestBody(required = false) RoadmapDtos.GenerateRoadmapRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.generateRoadmap(userId, body));
    }

    @GetMapping("/current")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> getCurrentRoadmap(
            HttpServletRequest request,
            @RequestParam(required = false) Long roleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.getCurrentRoadmap(userId, roleId));
    }

    @GetMapping("/attempt/{attemptId}")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> getRoadmapForAttempt(
            HttpServletRequest request,
            @PathVariable Long attemptId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.getRoadmapForAttempt(userId, attemptId));
    }

    @GetMapping("/history")
    public ResponseEntity<List<RoadmapDtos.RoadmapHistorySummaryDto>> listHistory(
            HttpServletRequest request,
            @RequestParam(required = false) Long roleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.listRoadmapHistory(userId, roleId));
    }

    @GetMapping("/{roadmapId}")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> getRoadmapById(
            HttpServletRequest request,
            @PathVariable Long roadmapId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.getRoadmapById(userId, roadmapId));
    }

    @PutMapping("/modules/{moduleId}/checklist")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> updateChecklist(
            HttpServletRequest request,
            @PathVariable Long moduleId,
            @Valid @RequestBody(required = false) RoadmapDtos.UpdateModuleChecklistRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.updateModuleChecklist(userId, moduleId, body));
    }

    @PostMapping("/modules/{moduleId}/complete")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> completeModule(
            HttpServletRequest request,
            @PathVariable Long moduleId,
            @Valid @RequestBody(required = false) RoadmapDtos.CompleteModuleRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.completeModule(userId, moduleId, body));
    }

    @PostMapping("/modules/{moduleId}/start")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> startModule(
            HttpServletRequest request,
            @PathVariable Long moduleId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.startModule(userId, moduleId));
    }

    @PostMapping("/modules/{moduleId}/time")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> trackModuleTime(
            HttpServletRequest request,
            @PathVariable Long moduleId,
            @Valid @RequestBody RoadmapDtos.TrackTimeRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.trackModuleTime(userId, moduleId, body.deltaSeconds()));
    }

    @PutMapping("/modules/{moduleId}/resources/{resourceId}/studied")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> markResourceStudied(
            HttpServletRequest request,
            @PathVariable Long moduleId,
            @PathVariable Long resourceId,
            @Valid @RequestBody(required = false) RoadmapDtos.MarkResourceStudiedRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.markResourceStudied(userId, moduleId, resourceId, body));
    }

    @PostMapping("/exercises/{exerciseId}/submit")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> submitExercise(
            HttpServletRequest request,
            @PathVariable Long exerciseId,
            @Valid @RequestBody RoadmapDtos.SubmitExerciseRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.submitExercise(userId, exerciseId, body));
    }

    @PostMapping("/projects/{miniProjectId}/submit")
    public ResponseEntity<RoadmapDtos.LearningRoadmapResponse> submitMiniProject(
            HttpServletRequest request,
            @PathVariable Long miniProjectId,
            @Valid @RequestBody RoadmapDtos.SubmitMiniProjectRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(roadmapService.submitMiniProject(userId, miniProjectId, body));
    }
}
