package com.skillgap.dto;

import com.skillgap.model.enums.AccomplishmentCategory;
import com.skillgap.model.enums.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ProfileDtos {

    private ProfileDtos() {}

    public record ProfileInfoDto(
            Long id,
            String fullName,
            String email,
            UserRole userRole,
            String profilePhotoUrl,
            Instant createdAt,
            Long primaryRoleId,
            String primaryRoleTitle,
            String primaryRoleCategory
    ) {}

    public record CareerProgressSummaryDto(
            Long currentRoleId,
            String currentRoleTitle,
            BigDecimal latestReadinessScore,
            String latestReadinessLabel,
            int completedAssessments,
            int completedLearningModules
    ) {}

    public record TimelineEntryDto(
            String entryKey,
            Long accomplishmentId,
            String source,
            boolean editable,
            String title,
            AccomplishmentCategory category,
            String categoryLabel,
            String description,
            LocalDate date,
            String displayDate,
            List<String> tags,
            String result,
            String externalUrl,
            String certificateUrl,
            String internalRoute,
            boolean highlighted,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record ProfileResponse(
            ProfileInfoDto profile,
            CareerProgressSummaryDto summary,
            List<TimelineEntryDto> timeline,
            List<RoleDtos.JobRoleDto> availableRoles
    ) {}

    public record UpdateProfileRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            String profilePhotoUrl,
            Long targetRoleId
    ) {}

    public record UpsertAccomplishmentRequest(
            @NotBlank @Size(min = 2, max = 180) String title,
            @NotNull AccomplishmentCategory category,
            @NotBlank @Size(min = 4, max = 500) String description,
            @NotBlank @Size(min = 7, max = 20) String date,
            List<String> tags,
            @Size(max = 120) String result,
            @Size(max = 500) String externalUrl,
            String certificateUrl,
            Boolean highlighted
    ) {}
}
