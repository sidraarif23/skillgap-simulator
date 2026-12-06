package com.skillgap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.ai.RoleAnalysisValidator;
import com.skillgap.dto.RoleDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.*;
import com.skillgap.model.enums.AttemptStatus;
import com.skillgap.model.enums.GoalStatus;
import com.skillgap.model.enums.RoleSourceType;
import com.skillgap.model.enums.RoleVisibility;
import com.skillgap.model.enums.SkillCategory;
import com.skillgap.model.enums.SkillImportance;
import com.skillgap.model.enums.SkillSourceType;
import com.skillgap.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Provides predefined & custom career roles, search/popular filtering,
 * role-skill mappings, and per-user career goal management.
 */
@Service
public class RoleService {

    private static final String JAVA_INTERN_CODE = "JAVA_INTERN";

    private final JobRoleRepository jobRoleRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final SkillRepository skillRepository;
    private final QuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final UserRoleGoalRepository userRoleGoalRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final RoleAnalysisValidator roleAnalysisValidator;
    private final ObjectMapper objectMapper;

    public RoleService(JobRoleRepository jobRoleRepository,
                       RoleSkillRepository roleSkillRepository,
                       SkillRepository skillRepository,
                       QuestionRepository questionRepository,
                       UserRepository userRepository,
                       UserRoleGoalRepository userRoleGoalRepository,
                       AssessmentAttemptRepository attemptRepository,
                       RoleAnalysisValidator roleAnalysisValidator,
                       ObjectMapper objectMapper) {
        this.jobRoleRepository = jobRoleRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.skillRepository = skillRepository;
        this.questionRepository = questionRepository;
        this.userRepository = userRepository;
        this.userRoleGoalRepository = userRoleGoalRepository;
        this.attemptRepository = attemptRepository;
        this.roleAnalysisValidator = roleAnalysisValidator;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.JobRoleDto> listRoles() {
        return listRoles(null, null, false);
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.JobRoleDto> listRoles(Long currentUserId, String query, boolean popularOnly) {
        List<JobRole> candidates = new ArrayList<>();
        if (popularOnly) {
            candidates.addAll(jobRoleRepository.findByActiveTrueAndVisibilityAndPopularTrueOrderByIdAsc(RoleVisibility.PUBLIC));
        } else {
            candidates.addAll(jobRoleRepository.findByActiveTrueAndVisibilityOrderByIdAsc(RoleVisibility.PUBLIC));
            if (currentUserId != null) {
                candidates.addAll(jobRoleRepository.findByCreatedByUserIdAndActiveTrueOrderByIdDesc(currentUserId));
            }
        }

        String normalizedQuery = normalizeTitle(query);
        return candidates.stream()
                .filter(role -> normalizedQuery.isEmpty()
                        || role.getNormalizedTitle().contains(normalizedQuery)
                        || role.getDescription().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                        || role.getCategory().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                .map(role -> toDto(role, currentUserId))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.JobRoleDto> listPopularRoles() {
        return listRoles(null, null, true);
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.SkillCatalogDto> listAvailableSkills() {
        return skillRepository.findAllByOrderByIdAsc().stream()
                .map(s -> new RoleDtos.SkillCatalogDto(s.getId(), s.getCode(), s.getName(), s.getDescription(), s.getCategory()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RoleDtos.RoleSkillMapDto getRoleSkillMap(Long roleId) {
        return getRoleSkillMap(roleId, null);
    }

    @Transactional(readOnly = true)
    public RoleDtos.RoleSkillMapDto getRoleSkillMap(Long roleId, Long currentUserId) {
        JobRole role = jobRoleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));
        assertRoleAccessible(role, currentUserId);

        List<RoleSkill> mappings = roleSkillRepository.findByRoleIdOrderByIdAsc(roleId);
        List<Long> skillIds = mappings.stream().map(rs -> rs.getSkill().getId()).toList();
        Map<Long, int[]> countsBySkill = loadQuestionCountsBySkill(skillIds);

        int totalAssessmentQuestions = 0;
        List<RoleDtos.RoleSkillDto> skillDtos = new ArrayList<>();

        for (RoleSkill rs : mappings) {
            Long skillId = rs.getSkill().getId();
            int[] counts = countsBySkill.getOrDefault(skillId, new int[]{0, 0});
            int assessmentCount = counts[0];
            int practiceCount = counts[1];
            totalAssessmentQuestions += assessmentCount;
            skillDtos.add(new RoleDtos.RoleSkillDto(
                    skillId,
                    rs.getSkill().getCode(),
                    rs.getSkill().getName(),
                    rs.getSkill().getDescription(),
                    rs.getSkill().getCategory(),
                    rs.getWeightPercent(),
                    rs.getDemonstratedThreshold(),
                    rs.getMinQuestions(),
                    rs.getImportance(),
                    rs.getRationale(),
                    rs.getPriorityOrder(),
                    assessmentCount,
                    practiceCount
            ));
        }

        return new RoleDtos.RoleSkillMapDto(toDto(role, currentUserId), skillDtos, totalAssessmentQuestions);
    }

    @Transactional
    public RoleDtos.JobRoleDto createCustomRole(Long userId, RoleDtos.CreateCustomRoleRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        String cleanTitle = roleAnalysisValidator.validateRoleName(request.title());
        String normalizedTitle = normalizeTitle(cleanTitle);

        Optional<JobRole> existingPublic = jobRoleRepository
                .findByVisibilityAndNormalizedTitle(RoleVisibility.PUBLIC, normalizedTitle);
        if (existingPublic.isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Role '" + existingPublic.get().getTitle() + "' already exists. Select it from the role catalog."
            );
        }

        Optional<JobRole> existingPrivate = jobRoleRepository
                .findByCreatedByUserIdAndNormalizedTitle(userId, normalizedTitle);
        if (existingPrivate.isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "You already created a custom role named '" + existingPrivate.get().getTitle() + "'."
            );
        }

        String category = (request.category() != null && !request.category().isBlank())
                ? collapseSpaces(request.category())
                : "Custom";
        String targetLevel = (request.targetLevel() != null && !request.targetLevel().isBlank())
                ? collapseSpaces(request.targetLevel())
                : "Entry-Level / Intern";
        String description = (request.description() != null && !request.description().isBlank())
                ? request.description().trim()
                : "Custom career goal focused on practical skills and readiness for " + cleanTitle + " (" + targetLevel + ").";

        boolean hasReviewedAiSkills = request.analyzedSkills() != null && !request.analyzedSkills().isEmpty();
        List<RoleDtos.AnalyzedSkillItem> normalizedAiSkills = List.of();
        List<Skill> fallbackSkills = List.of();

        if (hasReviewedAiSkills) {
            try {
                normalizedAiSkills = roleAnalysisValidator.deduplicateAndNormalize(request.analyzedSkills(), false);
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
            }
        } else {
            fallbackSkills = resolveSkillsForCustomRole(normalizedTitle, request.skillIds());
        }

        int finalSkillCount = hasReviewedAiSkills ? normalizedAiSkills.size() : fallbackSkills.size();
        String analysisSource = (request.analysisSource() != null && !request.analysisSource().isBlank())
                ? request.analysisSource().trim()
                : (hasReviewedAiSkills ? "AI_REVIEWED" : "CATALOG");

        JobRole role = new JobRole();
        role.setCode(generateUniqueRoleCode(userId, normalizedTitle));
        role.setTitle(cleanTitle);
        role.setNormalizedTitle(normalizedTitle);
        role.setDescription(description);
        role.setCategory(category);
        role.setSourceType(RoleSourceType.CUSTOM);
        role.setVisibility(RoleVisibility.PRIVATE);
        role.setPopular(false);
        role.setActive(true);
        role.setCreatedByUser(user);
        role.setMetadataJson(buildMetadataJson(targetLevel, finalSkillCount, analysisSource, hasReviewedAiSkills));
        role.setCreatedAt(Instant.now());

        JobRole savedRole = jobRoleRepository.save(role);
        if (hasReviewedAiSkills) {
            persistReviewedSkillMappings(savedRole, normalizedAiSkills);
        } else {
            persistEqualWeightSkillMappings(savedRole, fallbackSkills);
        }

        boolean shouldSelectAsGoal = request.selectAsGoal() == null || request.selectAsGoal();
        if (shouldSelectAsGoal) {
            upsertGoal(user, savedRole, true, null);
        }

        return toDto(savedRole, userId);
    }

    /**
     * Persists a user-reviewed AI skill map onto an existing predefined role (except JAVA_INTERN,
     * which is strictly protected) or creates a private personalized variant if the role already has attempts.
     */
    @Transactional
    public RoleDtos.RoleSkillMapDto applyAnalyzedSkillMap(
            Long userId,
            Long roleId,
            RoleDtos.CreateCustomRoleRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        JobRole role = jobRoleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));

        if (JAVA_INTERN_CODE.equals(role.getCode())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Java Developer Intern assessment structure is fixed and cannot be modified."
            );
        }
        assertRoleAccessible(role, userId);

        if (request.analyzedSkills() == null || request.analyzedSkills().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reviewed skills list is required.");
        }

        List<RoleDtos.AnalyzedSkillItem> normalizedSkills;
        try {
            normalizedSkills = roleAnalysisValidator.deduplicateAndNormalize(request.analyzedSkills(), false);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        // Preserve existing historical attempts if any already exist on a public predefined role
        if (role.getVisibility() == RoleVisibility.PUBLIC && attemptRepository.countByRoleId(role.getId()) > 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "This role already has recorded assessment attempts. Create a custom role variant to customize its skills."
            );
        }

        if (request.description() != null && !request.description().isBlank()) {
            role.setDescription(request.description().trim());
        }
        String targetLevel = (request.targetLevel() != null && !request.targetLevel().isBlank())
                ? collapseSpaces(request.targetLevel())
                : "Entry-Level / Intern";
        String analysisSource = (request.analysisSource() != null && !request.analysisSource().isBlank())
                ? request.analysisSource().trim()
                : "AI_REVIEWED";
        role.setMetadataJson(buildMetadataJson(targetLevel, normalizedSkills.size(), analysisSource, true));
        jobRoleRepository.save(role);

        List<RoleSkill> existingMappings = roleSkillRepository.findByRoleIdOrderByIdAsc(role.getId());
        if (!existingMappings.isEmpty()) {
            roleSkillRepository.deleteAll(existingMappings);
            roleSkillRepository.flush();
        }
        persistReviewedSkillMappings(role, normalizedSkills);
        upsertGoal(user, role, true, null);

        return getRoleSkillMap(role.getId(), userId);
    }

    @Transactional
    public RoleDtos.UserRoleGoalDto selectGoal(Long userId, RoleDtos.SelectGoalRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        JobRole role = jobRoleRepository.findById(request.roleId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));

        if (!role.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected role is not active.");
        }
        assertRoleAccessible(role, userId);

        boolean setAsPrimary = request.setAsPrimary() == null || request.setAsPrimary();
        String notes = request.notes() != null ? request.notes().trim() : null;
        UserRoleGoal savedGoal = upsertGoal(user, role, setAsPrimary, notes);
        return toGoalDto(savedGoal, userId);
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.UserRoleGoalDto> listUserGoals(Long userId, boolean includeArchived) {
        List<UserRoleGoal> goals = includeArchived
                ? userRoleGoalRepository.findByUserIdOrderByPrimaryDescSelectedAtDesc(userId)
                : userRoleGoalRepository.findByUserIdAndStatusOrderByPrimaryDescSelectedAtDesc(userId, GoalStatus.ACTIVE);
        if (goals.isEmpty()) {
            return List.of();
        }

        List<Long> roleIds = goals.stream().map(g -> g.getRole().getId()).distinct().toList();
        Map<Long, List<RoleSkill>> skillsByRole = new HashMap<>();
        Set<Long> allSkillIds = new HashSet<>();
        for (RoleSkill rs : roleSkillRepository.findByRoleIdInWithSkillOrderByIdAsc(roleIds)) {
            skillsByRole.computeIfAbsent(rs.getRole().getId(), k -> new ArrayList<>()).add(rs);
            allSkillIds.add(rs.getSkill().getId());
        }
        Map<Long, int[]> countsBySkill = loadQuestionCountsBySkill(allSkillIds);

        Map<Long, Integer> attemptCountsByRole = new HashMap<>();
        Map<Long, AssessmentAttempt> latestCompletedByRole = new HashMap<>();
        for (AssessmentAttempt a : attemptRepository.findAllWithRoleByUserId(userId)) {
            Long rId = a.getRole().getId();
            attemptCountsByRole.merge(rId, 1, Integer::sum);
            if (a.getStatus() == AttemptStatus.COMPLETED) {
                AssessmentAttempt prev = latestCompletedByRole.get(rId);
                if (prev == null || a.getAttemptNumber() > prev.getAttemptNumber()) {
                    latestCompletedByRole.put(rId, a);
                }
            }
        }

        return goals.stream()
                .map(goal -> {
                    JobRole role = goal.getRole();
                    Long rId = role.getId();
                    int availableQuestions = 0;
                    for (RoleSkill rs : skillsByRole.getOrDefault(rId, List.of())) {
                        availableQuestions += countsBySkill.getOrDefault(rs.getSkill().getId(), new int[]{0, 0})[0];
                    }
                    AssessmentAttempt latest = latestCompletedByRole.get(rId);
                    return new RoleDtos.UserRoleGoalDto(
                            goal.getId(),
                            rId,
                            role.getCode(),
                            role.getTitle(),
                            role.getDescription(),
                            role.getCategory(),
                            role.getSourceType(),
                            role.getVisibility(),
                            goal.getStatus(),
                            goal.isPrimary(),
                            goal.getNotes(),
                            goal.getSelectedAt(),
                            goal.getLastAssessedAt(),
                            attemptCountsByRole.getOrDefault(rId, 0),
                            latest != null ? latest.getOverallScore() : null,
                            latest != null ? latest.getReadinessLabel() : null,
                            availableQuestions
                    );
                })
                .toList();
    }

    private Map<Long, int[]> loadQuestionCountsBySkill(Collection<Long> skillIds) {
        Map<Long, int[]> map = new HashMap<>();
        if (skillIds == null || skillIds.isEmpty()) {
            return map;
        }
        for (Object[] row : questionRepository.countBySkillIdInGroupedByPracticeOnly(skillIds)) {
            Long skillId = ((Number) row[0]).longValue();
            boolean practiceOnly = Boolean.TRUE.equals(row[1]);
            int count = ((Number) row[2]).intValue();
            int[] pair = map.computeIfAbsent(skillId, k -> new int[]{0, 0});
            pair[practiceOnly ? 1 : 0] = count;
        }
        return map;
    }

    @Transactional
    public RoleDtos.UserRoleGoalDto archiveGoal(Long userId, Long goalId) {
        UserRoleGoal goal = userRoleGoalRepository.findById(goalId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Career goal not found."));
        if (!goal.getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot modify another user's career goal.");
        }
        goal.setStatus(GoalStatus.ARCHIVED);
        goal.setPrimary(false);
        UserRoleGoal saved = userRoleGoalRepository.save(goal);
        return toGoalDto(saved, userId);
    }

    public void assertRoleAccessible(JobRole role, Long currentUserId) {
        if (role.getVisibility() == RoleVisibility.PRIVATE) {
            if (currentUserId == null
                    || role.getCreatedByUser() == null
                    || !role.getCreatedByUser().getId().equals(currentUserId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "You do not have access to this private role.");
            }
        }
    }

    private UserRoleGoal upsertGoal(User user, JobRole role, boolean setAsPrimary, String notes) {
        if (setAsPrimary) {
            List<UserRoleGoal> existingGoals = userRoleGoalRepository.findByUserIdOrderByPrimaryDescSelectedAtDesc(user.getId());
            for (UserRoleGoal g : existingGoals) {
                if (g.isPrimary() && !g.getRole().getId().equals(role.getId())) {
                    g.setPrimary(false);
                    userRoleGoalRepository.save(g);
                }
            }
        }

        UserRoleGoal goal = userRoleGoalRepository.findByUserIdAndRoleId(user.getId(), role.getId())
                .orElseGet(() -> {
                    UserRoleGoal created = new UserRoleGoal();
                    created.setUser(user);
                    created.setRole(role);
                    created.setSelectedAt(Instant.now());
                    return created;
                });

        goal.setStatus(GoalStatus.ACTIVE);
        if (setAsPrimary) {
            goal.setPrimary(true);
        }
        if (notes != null && !notes.isEmpty()) {
            goal.setNotes(notes);
        }
        return userRoleGoalRepository.save(goal);
    }

    private List<Skill> resolveSkillsForCustomRole(String normalizedTitle, List<Long> requestedSkillIds) {
        if (requestedSkillIds != null && !requestedSkillIds.isEmpty()) {
            LinkedHashSet<Long> uniqueIds = new LinkedHashSet<>(requestedSkillIds);
            List<Skill> found = skillRepository.findAllById(uniqueIds);
            if (found.size() != uniqueIds.size()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "One or more selected skills do not exist.");
            }
            return found;
        }

        List<String> inferredCodes;
        if (normalizedTitle.contains("python") || normalizedTitle.contains("machine learning")
                || normalizedTitle.contains("ml") || normalizedTitle.contains("ai")
                || normalizedTitle.contains("data")) {
            inferredCodes = List.of("PYTHON_FUNDAMENTALS", "SQL", "DATA_STRUCTURES", "STATISTICS_BI");
        } else if (normalizedTitle.contains("frontend") || normalizedTitle.contains("ui")
                || normalizedTitle.contains("react") || normalizedTitle.contains("angular")) {
            inferredCodes = List.of("WEB_FRONTEND", "APIS_REST", "DATA_STRUCTURES", "SECURITY_FUNDAMENTALS");
        } else if (normalizedTitle.contains("devops") || normalizedTitle.contains("cloud")
                || normalizedTitle.contains("sre") || normalizedTitle.contains("platform")) {
            inferredCodes = List.of("LINUX_NETWORKING", "CLOUD_ARCHITECTURE", "CICD_CONTAINERS", "SECURITY_FUNDAMENTALS");
        } else if (normalizedTitle.contains("security") || normalizedTitle.contains("cyber")) {
            inferredCodes = List.of("SECURITY_FUNDAMENTALS", "LINUX_NETWORKING", "SQL", "PYTHON_FUNDAMENTALS");
        } else if (normalizedTitle.contains("java")) {
            inferredCodes = List.of("JAVA_FUNDAMENTALS", "OOP", "SQL", "DATA_STRUCTURES");
        } else {
            inferredCodes = List.of("OOP", "DATA_STRUCTURES", "SQL", "APIS_REST");
        }

        List<Skill> matched = skillRepository.findByCodeIn(inferredCodes);
        if (!matched.isEmpty()) {
            return matched;
        }
        List<Skill> fallback = skillRepository.findAllByOrderByIdAsc();
        return fallback.subList(0, Math.min(4, fallback.size()));
    }

    private void persistReviewedSkillMappings(JobRole role, List<RoleDtos.AnalyzedSkillItem> analyzedSkills) {
        for (int i = 0; i < analyzedSkills.size(); i++) {
            RoleDtos.AnalyzedSkillItem item = analyzedSkills.get(i);
            String cleanName = collapseSpaces(item.name());

            Skill skill = skillRepository.findByNameIgnoreCase(cleanName)
                    .orElseGet(() -> {
                        Skill created = new Skill();
                        created.setCode(generateUniqueSkillCode(cleanName));
                        created.setName(cleanName);
                        created.setDescription(item.description().trim());
                        created.setCategory(item.category());
                        created.setSourceType(SkillSourceType.AI_GENERATED);
                        return skillRepository.save(created);
                    });

            RoleSkill rs = new RoleSkill();
            rs.setRole(role);
            rs.setSkill(skill);
            rs.setWeightPercent(item.weight());
            rs.setDemonstratedThreshold(BigDecimal.valueOf(75.00));
            rs.setMinQuestions(2);
            rs.setImportance(item.importance());
            rs.setRationale(item.whyItMatters());
            rs.setPriorityOrder(i + 1);
            roleSkillRepository.save(rs);
        }
    }

    private void persistEqualWeightSkillMappings(JobRole role, List<Skill> skills) {
        if (skills.isEmpty()) {
            return;
        }
        int count = skills.size();
        BigDecimal baseWeight = BigDecimal.valueOf(100).divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal remainder = BigDecimal.valueOf(100).subtract(baseWeight.multiply(BigDecimal.valueOf(count)));

        for (int i = 0; i < count; i++) {
            RoleSkill rs = new RoleSkill();
            rs.setRole(role);
            rs.setSkill(skills.get(i));
            rs.setWeightPercent(i == 0 ? baseWeight.add(remainder) : baseWeight);
            rs.setDemonstratedThreshold(BigDecimal.valueOf(75.00));
            rs.setMinQuestions(2);
            rs.setImportance(SkillImportance.HIGH);
            rs.setPriorityOrder(i + 1);
            roleSkillRepository.save(rs);
        }
    }

    private String generateUniqueSkillCode(String skillName) {
        String slug = normalizeTitle(skillName)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "")
                .toUpperCase(Locale.ROOT);
        if (slug.isEmpty()) {
            slug = "SKILL";
        }
        String prefix = "AI_";
        int maxSlugLen = 68 - prefix.length();
        if (slug.length() > maxSlugLen) {
            slug = slug.substring(0, maxSlugLen);
        }
        String candidate = prefix + slug;
        int suffix = 2;
        while (skillRepository.existsByCode(candidate)) {
            candidate = prefix + slug + "_" + suffix++;
        }
        return candidate;
    }

    private String generateUniqueRoleCode(Long userId, String normalizedTitle) {
        String slug = normalizedTitle.replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "")
                .toUpperCase(Locale.ROOT);
        if (slug.isEmpty()) {
            slug = "ROLE";
        }
        String prefix = "CUST_" + userId + "_";
        int maxSlugLen = Math.max(8, 68 - prefix.length());
        if (slug.length() > maxSlugLen) {
            slug = slug.substring(0, maxSlugLen);
        }
        String candidate = prefix + slug;
        int suffix = 2;
        while (jobRoleRepository.existsByCode(candidate)) {
            candidate = prefix + slug + "_" + suffix++;
        }
        return candidate;
    }

    private String buildMetadataJson(String targetLevel, int skillCount, String analysisSource, boolean aiEnriched) {
        try {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("targetLevel", targetLevel);
            meta.put("skillCount", skillCount);
            meta.put("analysisSource", analysisSource);
            meta.put("aiEnriched", aiEnriched);
            return objectMapper.writeValueAsString(meta);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private RoleDtos.JobRoleDto toDto(JobRole role, Long currentUserId) {
        boolean owned = currentUserId != null
                && role.getCreatedByUser() != null
                && role.getCreatedByUser().getId().equals(currentUserId);
        return new RoleDtos.JobRoleDto(
                role.getId(),
                role.getCode(),
                role.getTitle(),
                role.getNormalizedTitle(),
                role.getDescription(),
                role.getCategory(),
                role.getSourceType(),
                role.getVisibility(),
                role.isPopular(),
                role.isActive(),
                owned,
                role.getMetadataJson()
        );
    }

    private RoleDtos.UserRoleGoalDto toGoalDto(UserRoleGoal goal, Long userId) {
        JobRole role = goal.getRole();
        int attemptCount = attemptRepository.countByUserIdAndRoleId(userId, role.getId());
        Optional<AssessmentAttempt> latestCompleted = attemptRepository
                .findTopByUserIdAndRoleIdAndStatusOrderByAttemptNumberDesc(userId, role.getId(), AttemptStatus.COMPLETED);

        int availableQuestions = 0;
        for (RoleSkill rs : roleSkillRepository.findByRoleIdOrderByIdAsc(role.getId())) {
            availableQuestions += questionRepository.findBySkillIdAndPracticeOnlyFalse(rs.getSkill().getId()).size();
        }

        return new RoleDtos.UserRoleGoalDto(
                goal.getId(),
                role.getId(),
                role.getCode(),
                role.getTitle(),
                role.getDescription(),
                role.getCategory(),
                role.getSourceType(),
                role.getVisibility(),
                goal.getStatus(),
                goal.isPrimary(),
                goal.getNotes(),
                goal.getSelectedAt(),
                goal.getLastAssessedAt(),
                attemptCount,
                latestCompleted.map(AssessmentAttempt::getOverallScore).orElse(null),
                latestCompleted.map(AssessmentAttempt::getReadinessLabel).orElse(null),
                availableQuestions
        );
    }

    public static String collapseSpaces(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("\\s+", " ");
    }

    public static String normalizeTitle(String raw) {
        return collapseSpaces(raw).toLowerCase(Locale.ROOT);
    }
}
