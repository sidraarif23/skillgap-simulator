package com.skillgap.controller;

import com.skillgap.dto.ProfileDtos;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<ProfileDtos.ProfileResponse> getProfile(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(profileService.getProfile(userId));
    }

    @PutMapping
    public ResponseEntity<ProfileDtos.ProfileResponse> updateProfile(
            HttpServletRequest request,
            @Valid @RequestBody ProfileDtos.UpdateProfileRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(profileService.updateProfile(userId, body));
    }

    @PostMapping("/accomplishments")
    public ResponseEntity<ProfileDtos.TimelineEntryDto> createAccomplishment(
            HttpServletRequest request,
            @Valid @RequestBody ProfileDtos.UpsertAccomplishmentRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(profileService.createAccomplishment(userId, body));
    }

    @PutMapping("/accomplishments/{accomplishmentId}")
    public ResponseEntity<ProfileDtos.TimelineEntryDto> updateAccomplishment(
            HttpServletRequest request,
            @PathVariable Long accomplishmentId,
            @Valid @RequestBody ProfileDtos.UpsertAccomplishmentRequest body) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(profileService.updateAccomplishment(userId, accomplishmentId, body));
    }

    @DeleteMapping("/accomplishments/{accomplishmentId}")
    public ResponseEntity<Void> deleteAccomplishment(
            HttpServletRequest request,
            @PathVariable Long accomplishmentId) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        profileService.deleteAccomplishment(userId, accomplishmentId);
        return ResponseEntity.noContent().build();
    }
}
