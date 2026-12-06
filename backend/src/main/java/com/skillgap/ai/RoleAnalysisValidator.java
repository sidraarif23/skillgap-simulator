package com.skillgap.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.dto.RoleDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.enums.SkillCategory;
import com.skillgap.model.enums.SkillImportance;
import com.skillgap.service.RoleService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Strictly validates, deduplicates, and normalizes AI-generated or user-reviewed
 * role analysis payloads so weights always sum to 100.00% and no corrupt data is persisted.
 */
@Component
public class RoleAnalysisValidator {

    public static final int MIN_SKILLS = 5;
    public static final int MAX_SKILLS = 12;

    private final ObjectMapper objectMapper;

    public RoleAnalysisValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String validateRoleName(String rawRoleName) {
        String clean = RoleService.collapseSpaces(rawRoleName);
        if (clean.length() < 2 || clean.length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Role name must be between 2 and 120 characters.");
        }
        if (!clean.matches(".*[a-zA-Z].*")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Role name must contain alphabetic characters.");
        }
        return clean;
    }

    /**
     * Parses raw LLM JSON text, enforces structural constraints, deduplicates skills,
     * and normalizes weights to sum to exactly 100.00.
     */
    public ValidatedRoleAnalysis parseAndValidateRawJson(String rawJson, String requestedRoleName) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new IllegalArgumentException("AI response was empty.");
        }

        String cleanedJson = stripMarkdownFences(rawJson);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleanedJson);
        } catch (Exception ex) {
            throw new IllegalArgumentException("AI response is not valid JSON.", ex);
        }

        if (!root.isObject()) {
            throw new IllegalArgumentException("AI response root must be a JSON object.");
        }

        String cleanRequested = validateRoleName(requestedRoleName);
        String aiRoleName = RoleService.collapseSpaces(root.path("roleName").asText(""));
        String finalRoleName = aiRoleName.length() >= 2 && aiRoleName.length() <= 120 ? aiRoleName : cleanRequested;

        String description = RoleService.collapseSpaces(root.path("description").asText(""));
        if (description.length() < 10) {
            throw new IllegalArgumentException("AI response missing meaningful role description.");
        }

        String category = RoleService.collapseSpaces(root.path("category").asText(""));
        if (category.isEmpty()) {
            category = inferRoleCategory(finalRoleName);
        }

        JsonNode skillsNode = root.path("skills");
        if (!skillsNode.isArray() || skillsNode.isEmpty()) {
            throw new IllegalArgumentException("AI response missing non-empty skills array.");
        }

        List<RoleDtos.AnalyzedSkillItem> rawItems = new ArrayList<>();
        for (JsonNode node : skillsNode) {
            if (!node.isObject()) {
                throw new IllegalArgumentException("Each skill entry must be a JSON object.");
            }
            String skillName = RoleService.collapseSpaces(node.path("name").asText(""));
            if (skillName.length() < 2 || skillName.length() > 120 || !skillName.matches(".*[a-zA-Z].*")) {
                throw new IllegalArgumentException("Invalid skill name in AI response: '" + skillName + "'");
            }

            SkillCategory skillCategory = parseCategory(node.path("category").asText(""));
            SkillImportance importance = parseImportance(node.path("importance").asText(""));

            String skillDesc = RoleService.collapseSpaces(node.path("description").asText(""));
            if (skillDesc.length() < 5) {
                throw new IllegalArgumentException("Missing description for skill '" + skillName + "'");
            }

            JsonNode weightNode = node.path("weight");
            if (!weightNode.isNumber()) {
                throw new IllegalArgumentException("Missing numeric weight for skill '" + skillName + "'");
            }
            BigDecimal weight = weightNode.decimalValue();
            if (weight.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Skill weight must be positive for '" + skillName + "'");
            }

            String why = RoleService.collapseSpaces(node.path("whyItMatters").asText(""));
            if (why.isEmpty()) {
                why = RoleService.collapseSpaces(node.path("rationale").asText(""));
            }
            if (why.isEmpty()) {
                why = "Essential for performing core responsibilities of a " + finalRoleName + ".";
            }

            rawItems.add(new RoleDtos.AnalyzedSkillItem(
                    skillName,
                    skillCategory,
                    skillDesc,
                    weight,
                    importance,
                    why
            ));
        }

        List<RoleDtos.AnalyzedSkillItem> validatedSkills = deduplicateAndNormalize(rawItems, true);
        return new ValidatedRoleAnalysis(finalRoleName, description, category, validatedSkills);
    }

    /**
     * Validates and normalizes an already-structured skill list (used both for AI output and user edits).
     */
    public List<RoleDtos.AnalyzedSkillItem> deduplicateAndNormalize(
            List<RoleDtos.AnalyzedSkillItem> inputSkills,
            boolean enforceMinCount) {
        if (inputSkills == null || inputSkills.isEmpty()) {
            throw new IllegalArgumentException("At least one skill is required.");
        }

        // Deduplicate by normalized skill name, merging weights and retaining highest importance
        Map<String, RoleDtos.AnalyzedSkillItem> uniqueByName = new LinkedHashMap<>();
        for (RoleDtos.AnalyzedSkillItem item : inputSkills) {
            String cleanName = RoleService.collapseSpaces(item.name());
            String key = RoleService.normalizeTitle(cleanName);
            if (key.isEmpty()) {
                continue;
            }
            if (item.weight() == null || item.weight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Skill weight must be positive for '" + cleanName + "'");
            }

            String why = item.whyItMatters() != null && !item.whyItMatters().isBlank()
                    ? item.whyItMatters().trim()
                    : "Supports core competency in " + cleanName + ".";

            RoleDtos.AnalyzedSkillItem existing = uniqueByName.get(key);
            if (existing == null) {
                uniqueByName.put(key, new RoleDtos.AnalyzedSkillItem(
                        cleanName,
                        item.category(),
                        item.description().trim(),
                        item.weight(),
                        item.importance(),
                        why
                ));
            } else {
                SkillImportance stronger = existing.importance().ordinal() <= item.importance().ordinal()
                        ? existing.importance()
                        : item.importance();
                uniqueByName.put(key, new RoleDtos.AnalyzedSkillItem(
                        existing.name(),
                        existing.category(),
                        existing.description(),
                        existing.weight().add(item.weight()),
                        stronger,
                        existing.whyItMatters()
                ));
            }
        }

        List<RoleDtos.AnalyzedSkillItem> items = new ArrayList<>(uniqueByName.values());
        if (enforceMinCount && items.size() < MIN_SKILLS) {
            throw new IllegalArgumentException(
                    "Expected at least " + MIN_SKILLS + " distinct skills after deduplication, got " + items.size()
            );
        }

        if (items.size() > MAX_SKILLS) {
            items.sort(Comparator.comparing(RoleDtos.AnalyzedSkillItem::weight).reversed());
            items = new ArrayList<>(items.subList(0, MAX_SKILLS));
        }

        return normalizeWeightsTo100(items);
    }

    public List<RoleDtos.AnalyzedSkillItem> normalizeWeightsTo100(List<RoleDtos.AnalyzedSkillItem> items) {
        BigDecimal total = items.stream()
                .map(RoleDtos.AnalyzedSkillItem::weight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Total skill weight must be positive.");
        }

        BigDecimal hundred = BigDecimal.valueOf(100);
        List<BigDecimal> scaled = new ArrayList<>(items.size());
        BigDecimal runningSum = BigDecimal.ZERO;
        int maxIdx = 0;

        for (int i = 0; i < items.size(); i++) {
            BigDecimal w = items.get(i).weight()
                    .multiply(hundred)
                    .divide(total, 2, RoundingMode.HALF_UP);
            if (w.compareTo(BigDecimal.ONE) < 0) {
                w = BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
            }
            scaled.add(w);
            runningSum = runningSum.add(w);
            if (w.compareTo(scaled.get(maxIdx)) > 0) {
                maxIdx = i;
            }
        }

        BigDecimal diff = hundred.setScale(2, RoundingMode.HALF_UP).subtract(runningSum);
        if (diff.compareTo(BigDecimal.ZERO) != 0) {
            scaled.set(maxIdx, scaled.get(maxIdx).add(diff));
        }

        List<RoleDtos.AnalyzedSkillItem> normalized = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            RoleDtos.AnalyzedSkillItem src = items.get(i);
            normalized.add(new RoleDtos.AnalyzedSkillItem(
                    src.name(),
                    src.category(),
                    src.description(),
                    scaled.get(i),
                    src.importance(),
                    src.whyItMatters()
            ));
        }
        return normalized;
    }

    private SkillCategory parseCategory(String raw) {
        String norm = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        return switch (norm) {
            case "TECHNICAL", "CORE", "CORE_TECHNICAL" -> SkillCategory.TECHNICAL;
            case "FOUNDATIONAL", "FOUNDATION", "FUNDAMENTALS" -> SkillCategory.FOUNDATIONAL;
            case "SUPPORTING", "SUPPORT", "TOOLS", "SOFT" -> SkillCategory.SUPPORTING;
            default -> throw new IllegalArgumentException("Invalid skill category: '" + raw + "'");
        };
    }

    private SkillImportance parseImportance(String raw) {
        String norm = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        return switch (norm) {
            case "HIGH", "CRITICAL", "ESSENTIAL" -> SkillImportance.HIGH;
            case "MEDIUM", "MODERATE" -> SkillImportance.MEDIUM;
            case "LOW", "NICE_TO_HAVE", "OPTIONAL" -> SkillImportance.LOW;
            default -> throw new IllegalArgumentException("Invalid skill importance: '" + raw + "'");
        };
    }

    private String stripMarkdownFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceAll("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceAll("\\s*```$", "");
        }
        return trimmed.trim();
    }

    public String inferRoleCategory(String roleName) {
        String lower = roleName.toLowerCase(Locale.ROOT);
        if (lower.contains("machine learning") || lower.contains("data") || lower.contains("ai")) {
            return "Data & AI";
        }
        if (lower.contains("frontend") || lower.contains("ui")) {
            return "Frontend";
        }
        if (lower.contains("full stack") || lower.contains("fullstack")) {
            return "Full Stack";
        }
        if (lower.contains("devops") || lower.contains("cloud") || lower.contains("sre")) {
            return "Cloud & DevOps";
        }
        if (lower.contains("security") || lower.contains("cyber")) {
            return "Security";
        }
        if (lower.contains("backend") || lower.contains("java") || lower.contains("python")) {
            return "Backend";
        }
        return "Custom";
    }

    public record ValidatedRoleAnalysis(
            String roleName,
            String description,
            String category,
            List<RoleDtos.AnalyzedSkillItem> skills
    ) {}
}
