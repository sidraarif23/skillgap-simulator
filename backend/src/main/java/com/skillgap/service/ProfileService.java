package com.skillgap.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.dto.ProfileDtos;
import com.skillgap.dto.RoleDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.AccomplishmentCategory;
import com.skillgap.model.enums.AttemptStatus;
import com.skillgap.model.enums.GoalStatus;
import com.skillgap.model.enums.ModuleStatus;
import com.skillgap.model.enums.ProficiencyStatus;
import com.skillgap.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Manages minimal user profile info, compact verified career progress summary,
 * manual accomplishment CRUD, and chronological integration of real platform milestones.
 */
@Service
public class ProfileService {

    private static final int MAX_PHOTO_CHARS = 250_000;
    private static final int MAX_CERTIFICATE_CHARS = 750_000;
    private static final int MAX_TAGS = 8;
    private static final DateTimeFormatter MONTH_YEAR_FORMATTER =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final Pattern SAFE_DATA_IMAGE_PREFIX = Pattern.compile(
            "^data:image/(png|jpeg|jpg|webp);base64,[A-Za-z0-9+/=]+$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SAFE_CERTIFICATE_DATA_PREFIX = Pattern.compile(
            "^data:(application/pdf|image/(png|jpeg|jpg|webp));base64,[A-Za-z0-9+/=]+$",
            Pattern.CASE_INSENSITIVE
    );

    private final UserRepository userRepository;
    private final UserAccomplishmentRepository accomplishmentRepository;
    private final UserRoleGoalRepository goalRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final SkillResultRepository skillResultRepository;
    private final ModuleProgressRepository moduleProgressRepository;
    private final MiniProjectSubmissionRepository miniProjectSubmissionRepository;
    private final RoleService roleService;
    private final ObjectMapper objectMapper;

    public ProfileService(
            UserRepository userRepository,
            UserAccomplishmentRepository accomplishmentRepository,
            UserRoleGoalRepository goalRepository,
            AssessmentAttemptRepository attemptRepository,
            SkillResultRepository skillResultRepository,
            ModuleProgressRepository moduleProgressRepository,
            MiniProjectSubmissionRepository miniProjectSubmissionRepository,
            RoleService roleService,
            ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.accomplishmentRepository = accomplishmentRepository;
        this.goalRepository = goalRepository;
        this.attemptRepository = attemptRepository;
        this.skillResultRepository = skillResultRepository;
        this.moduleProgressRepository = moduleProgressRepository;
        this.miniProjectSubmissionRepository = miniProjectSubmissionRepository;
        this.roleService = roleService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ProfileDtos.ProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        List<UserRoleGoal> activeGoals = goalRepository
                .findByUserIdAndStatusOrderByPrimaryDescSelectedAtDesc(userId, GoalStatus.ACTIVE);
        UserRoleGoal primaryGoal = activeGoals.stream()
                .filter(UserRoleGoal::isPrimary)
                .findFirst()
                .orElse(activeGoals.isEmpty() ? null : activeGoals.get(0));

        List<AssessmentAttempt> completedAttempts = attemptRepository
                .findByUserIdAndStatusWithRoleOrderByAttemptNumberAsc(userId, AttemptStatus.COMPLETED);
        List<ModuleProgress> completedModules = moduleProgressRepository
                .findCompletedWithDetailsByUserId(userId, ModuleStatus.COMPLETED);
        List<MiniProjectSubmission> passedProjects = miniProjectSubmissionRepository
                .findPassedWithDetailsByUserId(userId);
        List<UserAccomplishment> userAccomplishments = accomplishmentRepository
                .findByUserIdOrderByAccomplishmentDateDescIdDesc(userId);

        JobRole activeRole = primaryGoal != null
                ? primaryGoal.getRole()
                : (!completedAttempts.isEmpty() ? completedAttempts.get(completedAttempts.size() - 1).getRole() : null);

        AssessmentAttempt latestAttemptForRole = resolveLatestAttempt(completedAttempts, activeRole);

        ProfileDtos.ProfileInfoDto profileInfo = new ProfileDtos.ProfileInfoDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getUserRole(),
                user.getProfilePhotoUrl(),
                user.getCreatedAt(),
                activeRole != null ? activeRole.getId() : null,
                activeRole != null ? activeRole.getTitle() : null,
                activeRole != null ? activeRole.getCategory() : null
        );

        ProfileDtos.CareerProgressSummaryDto summary = new ProfileDtos.CareerProgressSummaryDto(
                activeRole != null ? activeRole.getId() : null,
                activeRole != null ? activeRole.getTitle() : "No career role selected yet",
                latestAttemptForRole != null ? latestAttemptForRole.getOverallScore() : null,
                latestAttemptForRole != null ? latestAttemptForRole.getReadinessLabel() : null,
                completedAttempts.size(),
                completedModules.size()
        );

        List<ProfileDtos.TimelineEntryDto> timeline = buildUnifiedTimeline(
                userAccomplishments, completedAttempts, completedModules, passedProjects);

        List<RoleDtos.JobRoleDto> availableRoles = roleService.listRoles(userId, null, false);

        return new ProfileDtos.ProfileResponse(profileInfo, summary, timeline, availableRoles);
    }

    @Transactional
    public ProfileDtos.ProfileResponse updateProfile(Long userId, ProfileDtos.UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        String cleanName = collapseSpaces(request.fullName());
        if (cleanName.length() < 2 || cleanName.length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Full name must be between 2 and 120 characters.");
        }
        user.setFullName(cleanName);
        user.setProfilePhotoUrl(validateProfilePhotoUrl(request.profilePhotoUrl()));
        userRepository.save(user);

        if (request.targetRoleId() != null) {
            roleService.selectGoal(userId, new RoleDtos.SelectGoalRequest(request.targetRoleId(), true, null));
        }

        return getProfile(userId);
    }

    @Transactional
    public ProfileDtos.TimelineEntryDto createAccomplishment(
            Long userId,
            ProfileDtos.UpsertAccomplishmentRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        UserAccomplishment entity = new UserAccomplishment();
        entity.setUser(user);
        applyAccomplishmentFields(entity, request);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());

        UserAccomplishment saved = accomplishmentRepository.save(entity);
        return toUserTimelineDto(saved);
    }

    @Transactional
    public ProfileDtos.TimelineEntryDto updateAccomplishment(
            Long userId,
            Long accomplishmentId,
            ProfileDtos.UpsertAccomplishmentRequest request) {
        UserAccomplishment entity = accomplishmentRepository.findByIdAndUserId(accomplishmentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Accomplishment not found."));

        applyAccomplishmentFields(entity, request);
        entity.setUpdatedAt(Instant.now());
        UserAccomplishment saved = accomplishmentRepository.save(entity);
        return toUserTimelineDto(saved);
    }

    @Transactional
    public void deleteAccomplishment(Long userId, Long accomplishmentId) {
        UserAccomplishment entity = accomplishmentRepository.findByIdAndUserId(accomplishmentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Accomplishment not found."));
        accomplishmentRepository.delete(entity);
    }

    private void applyAccomplishmentFields(
            UserAccomplishment entity,
            ProfileDtos.UpsertAccomplishmentRequest request) {
        String title = collapseSpaces(request.title());
        if (title.length() < 2 || title.length() > 180) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Title must be between 2 and 180 characters.");
        }
        String description = request.description() != null ? request.description().trim() : "";
        if (description.length() < 4 || description.length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Description must be between 4 and 500 characters.");
        }

        entity.setTitle(title);
        entity.setCategory(request.category());
        entity.setDescription(description);
        entity.setAccomplishmentDate(parseDate(request.date()));
        entity.setTagsJson(toJson(sanitizeTags(request.tags())));
        entity.setResult(cleanOptionalText(request.result(), 120));
        entity.setExternalUrl(validateExternalHttpUrl(request.externalUrl()));
        entity.setCertificateUrl(validateCertificateUrl(request.certificateUrl()));
        entity.setHighlighted(Boolean.TRUE.equals(request.highlighted()));
    }

    private List<ProfileDtos.TimelineEntryDto> buildUnifiedTimeline(
            List<UserAccomplishment> userEntries,
            List<AssessmentAttempt> completedAttempts,
            List<ModuleProgress> completedModules,
            List<MiniProjectSubmission> passedProjects) {
        List<ProfileDtos.TimelineEntryDto> entries = new ArrayList<>();

        for (UserAccomplishment ua : userEntries) {
            entries.add(toUserTimelineDto(ua));
        }

        // Only award platform skill achievements when an ENTIRE skill reaches DEMONSTRATED proficiency
        // (never merely because a single assessment attempt finished without achieving the full skill).
        if (!completedAttempts.isEmpty()) {
            List<AssessmentAttempt> orderedAttempts = completedAttempts.stream()
                    .sorted(Comparator.comparing(
                                    (AssessmentAttempt a) -> a.getCompletedAt() != null ? a.getCompletedAt() : a.getStartedAt())
                            .thenComparing(AssessmentAttempt::getId))
                    .toList();

            List<Long> attemptIds = orderedAttempts.stream().map(AssessmentAttempt::getId).toList();
            Map<Long, List<SkillResult>> resultsByAttempt = new HashMap<>();
            for (SkillResult sr : skillResultRepository.findByAttemptIdInOrderByIdAsc(attemptIds)) {
                resultsByAttempt.computeIfAbsent(sr.getAttempt().getId(), k -> new ArrayList<>()).add(sr);
            }

            Map<Long, ProfileDtos.TimelineEntryDto> achievedSkillsById = new LinkedHashMap<>();
            Map<Long, ProfileDtos.TimelineEntryDto> achievedRolesById = new LinkedHashMap<>();

            for (AssessmentAttempt attempt : orderedAttempts) {
                Instant completedAt = attempt.getCompletedAt() != null ? attempt.getCompletedAt() : attempt.getStartedAt();
                LocalDate date = completedAt.atZone(ZoneOffset.UTC).toLocalDate();
                List<SkillResult> attemptResults = resultsByAttempt.getOrDefault(attempt.getId(), List.of());

                for (SkillResult sr : attemptResults) {
                    if (sr.getProficiencyStatus() == ProficiencyStatus.DEMONSTRATED) {
                        Skill skill = sr.getSkill();
                        String pctStr = sr.getPercentage() != null
                                ? sr.getPercentage().stripTrailingZeros().toPlainString() + "%"
                                : "Demonstrated";
                        achievedSkillsById.put(skill.getId(), new ProfileDtos.TimelineEntryDto(
                                "platform-skill-" + skill.getId(),
                                null,
                                "PLATFORM",
                                false,
                                "Skill Achieved: " + skill.getName(),
                                AccomplishmentCategory.LEARNING_MILESTONE,
                                AccomplishmentCategory.LEARNING_MILESTONE.getDisplayLabel(),
                                "Demonstrated full mastery (" + pctStr + " across "
                                        + sr.getQuestionsAttempted() + "/" + sr.getQuestionsTotal()
                                        + " tasks) in " + attempt.getRole().getTitle() + ".",
                                date,
                                MONTH_YEAR_FORMATTER.format(date),
                                List.of(skill.getCategory().name(), attempt.getRole().getTitle()),
                                "Skill Demonstrated (" + pctStr + ")",
                                null,
                                null,
                                "/attempts/" + attempt.getId() + "/report",
                                true,
                                completedAt,
                                completedAt
                        ));
                    }
                }

                if (!attemptResults.isEmpty() && attemptResults.stream()
                        .allMatch(sr -> sr.getProficiencyStatus() == ProficiencyStatus.DEMONSTRATED)) {
                    JobRole role = attempt.getRole();
                    String scoreStr = attempt.getOverallScore() != null
                            ? attempt.getOverallScore().stripTrailingZeros().toPlainString() + "%"
                            : "100%";
                    achievedRolesById.put(role.getId(), new ProfileDtos.TimelineEntryDto(
                            "platform-role-mastery-" + role.getId(),
                            null,
                            "PLATFORM",
                            false,
                            "Full Role Mastery: " + role.getTitle(),
                            AccomplishmentCategory.LEARNING_MILESTONE,
                            AccomplishmentCategory.LEARNING_MILESTONE.getDisplayLabel(),
                            "Achieved Demonstrated status across all " + attemptResults.size()
                                    + " mapped skills in " + role.getTitle() + " (" + scoreStr + ").",
                            date,
                            MONTH_YEAR_FORMATTER.format(date),
                            List.of(role.getCategory(), "Full Skill Set"),
                            attempt.getReadinessLabel() != null ? attempt.getReadinessLabel() : scoreStr,
                            null,
                            null,
                            "/attempts/" + attempt.getId() + "/report",
                            true,
                            completedAt,
                            completedAt
                    ));
                }
            }

            entries.addAll(achievedSkillsById.values());
            entries.addAll(achievedRolesById.values());
        }

        for (ModuleProgress mp : completedModules) {
            Instant completedAt = mp.getCompletedAt() != null ? mp.getCompletedAt() : mp.getUpdatedAt();
            LocalDate date = completedAt.atZone(ZoneOffset.UTC).toLocalDate();
            RoadmapModule module = mp.getModule();
            Skill skill = module.getSkill();

            entries.add(new ProfileDtos.TimelineEntryDto(
                    "platform-module-" + mp.getId(),
                    null,
                    "PLATFORM",
                    false,
                    "Completed Module: " + module.getTitle(),
                    AccomplishmentCategory.LEARNING_MILESTONE,
                    AccomplishmentCategory.LEARNING_MILESTONE.getDisplayLabel(),
                    "Satisfied all learning resources, practice exercises, and checklist criteria for " + skill.getName() + ".",
                    date,
                    MONTH_YEAR_FORMATTER.format(date),
                    List.of(skill.getName(), module.getRoadmap().getRole().getTitle()),
                    "Completed",
                    null,
                    null,
                    "/roadmap?roleId=" + module.getRoadmap().getRole().getId(),
                    false,
                    completedAt,
                    completedAt
            ));
        }

        for (MiniProjectSubmission mps : passedProjects) {
            Instant submittedAt = mps.getSubmittedAt();
            LocalDate date = submittedAt.atZone(ZoneOffset.UTC).toLocalDate();
            ModuleMiniProject project = mps.getMiniProject();
            RoadmapModule module = project.getModule();
            String verifiedArtifact = safeOptionalHttpUrl(mps.getArtifactUrl());

            entries.add(new ProfileDtos.TimelineEntryDto(
                    "platform-project-" + mps.getId(),
                    null,
                    "PLATFORM",
                    false,
                    project.getTitle(),
                    AccomplishmentCategory.COMPLETED_PROJECT,
                    AccomplishmentCategory.COMPLETED_PROJECT.getDisplayLabel(),
                    "Verified practical project passed for " + module.getSkill().getName() + ".",
                    date,
                    MONTH_YEAR_FORMATTER.format(date),
                    List.of(module.getSkill().getName(), "Mini-Project"),
                    "Passed (" + mps.getEarnedScore().stripTrailingZeros().toPlainString()
                            + "/" + mps.getMaxScore().stripTrailingZeros().toPlainString() + ")",
                    verifiedArtifact,
                    null,
                    "/roadmap?roleId=" + module.getRoadmap().getRole().getId(),
                    true,
                    submittedAt,
                    submittedAt
            ));
        }

        entries.sort(Comparator.comparing(ProfileDtos.TimelineEntryDto::date, Comparator.reverseOrder())
                .thenComparing(ProfileDtos.TimelineEntryDto::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ProfileDtos.TimelineEntryDto::entryKey));

        return entries;
    }

    private ProfileDtos.TimelineEntryDto toUserTimelineDto(UserAccomplishment ua) {
        return new ProfileDtos.TimelineEntryDto(
                "user-" + ua.getId(),
                ua.getId(),
                "USER",
                true,
                ua.getTitle(),
                ua.getCategory(),
                ua.getCategory().getDisplayLabel(),
                ua.getDescription(),
                ua.getAccomplishmentDate(),
                MONTH_YEAR_FORMATTER.format(ua.getAccomplishmentDate()),
                parseTags(ua.getTagsJson()),
                ua.getResult(),
                ua.getExternalUrl(),
                ua.getCertificateUrl(),
                null,
                ua.isHighlighted(),
                ua.getCreatedAt(),
                ua.getUpdatedAt()
        );
    }

    private AssessmentAttempt resolveLatestAttempt(List<AssessmentAttempt> completedAttempts, JobRole activeRole) {
        if (completedAttempts.isEmpty()) {
            return null;
        }
        if (activeRole != null) {
            Optional<AssessmentAttempt> match = completedAttempts.stream()
                    .filter(a -> a.getRole().getId().equals(activeRole.getId()))
                    .max(Comparator.comparingInt(AssessmentAttempt::getAttemptNumber)
                            .thenComparing(AssessmentAttempt::getId));
            if (match.isPresent()) {
                return match.get();
            }
        }
        return completedAttempts.stream()
                .max(Comparator.comparing(AssessmentAttempt::getCompletedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(AssessmentAttempt::getId))
                .orElse(null);
    }

    private LocalDate parseDate(String rawDate) {
        String trimmed = rawDate != null ? rawDate.trim() : "";
        try {
            if (trimmed.matches("^\\d{4}-\\d{2}$")) {
                return YearMonth.parse(trimmed).atDay(1);
            }
            if (trimmed.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                return LocalDate.parse(trimmed);
            }
        } catch (Exception ignored) {
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "Date must be in YYYY-MM or YYYY-MM-DD format.");
    }

    private String validateProfilePhotoUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_PHOTO_CHARS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Profile photo payload is too large (max ~180 KB image).");
        }
        if (SAFE_DATA_IMAGE_PREFIX.matcher(trimmed).matches()) {
            return trimmed;
        }
        return validateExternalHttpUrl(trimmed);
    }

    private String validateCertificateUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_CERTIFICATE_CHARS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Certificate file is too large (max ~500 KB).");
        }
        if (SAFE_CERTIFICATE_DATA_PREFIX.matcher(trimmed).matches()) {
            return trimmed;
        }
        return validateExternalHttpUrl(trimmed);
    }

    private String validateExternalHttpUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "External URL must not exceed 500 characters.");
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if ((!"http".equals(scheme) && !"https".equals(scheme))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "External URL must be a valid http:// or https:// link.");
            }
            return trimmed;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "External URL is not valid.");
        }
    }

    private String safeOptionalHttpUrl(String raw) {
        try {
            return validateExternalHttpUrl(raw);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<String> sanitizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return List.of();
        }
        List<String> clean = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String t : rawTags) {
            String normalized = collapseSpaces(t);
            if (!normalized.isEmpty() && seen.add(normalized.toLowerCase(Locale.ROOT))) {
                clean.add(normalized.length() > 40 ? normalized.substring(0, 40) : normalized);
                if (clean.size() >= MAX_TAGS) {
                    break;
                }
            }
        }
        return clean;
    }

    private String cleanOptionalText(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String clean = collapseSpaces(raw);
        return clean.length() > maxLen ? clean.substring(0, maxLen) : clean;
    }

    private String collapseSpaces(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private List<String> parseTags(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "[]";
        }
    }
}
