package com.skillgap.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.model.Skill;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.ResourceType;
import com.skillgap.service.ResourceUrlVerifier;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Validates structured AI-generated learning roadmaps before saving:
 * enforces real role skill associations, valid DAG prerequisites (no self-loops or cycles),
 * required learning fields, trusted verified resource URLs, and blocks AI from pre-marking modules completed.
 */
@Component
public class RoadmapGenerationValidator {

    private final ObjectMapper objectMapper;
    private final ResourceUrlVerifier urlVerifier;

    public RoadmapGenerationValidator(ObjectMapper objectMapper, ResourceUrlVerifier urlVerifier) {
        this.objectMapper = objectMapper;
        this.urlVerifier = urlVerifier;
    }

    public record ValidatedResourceSpec(
            String title,
            ResourceType resourceType,
            String provider,
            String url,
            boolean urlVerified,
            String description,
            String contentBody,
            int estimatedMinutes
    ) {}

    public record ValidatedModuleSpec(
            String skillCode,
            String title,
            Difficulty difficulty,
            int estimatedMinutes,
            List<String> prerequisiteSkillCodes,
            String prerequisitesSummary,
            List<String> learningObjectives,
            List<String> learningTopics,
            List<String> practiceExercisePrompts,
            String practicalAssignment,
            List<ValidatedResourceSpec> resources
    ) {}

    public record ValidatedRoadmapSpec(
            String title,
            String summary,
            Map<String, ValidatedModuleSpec> modulesBySkillCode
    ) {}

    public ValidatedRoadmapSpec parseAndValidate(String rawJson, Map<String, Skill> validSkillsByCode) {
        String cleaned = stripCodeFences(rawJson);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("AI returned invalid JSON for learning roadmap.", ex);
        }

        String title = root.path("title").asText("").trim();
        String summary = root.path("summary").asText("").trim();
        JsonNode modulesNode = root.path("modules");
        if (!modulesNode.isArray() || modulesNode.isEmpty()) {
            throw new IllegalArgumentException("Roadmap output must include a non-empty 'modules' array.");
        }

        Map<String, Skill> normalizedNameMap = new HashMap<>();
        for (Skill s : validSkillsByCode.values()) {
            normalizedNameMap.put(s.getCode().toUpperCase(Locale.ROOT), s);
            normalizedNameMap.put(s.getName().trim().toLowerCase(Locale.ROOT), s);
        }

        Map<String, ValidatedModuleSpec> bySkill = new LinkedHashMap<>();
        Map<String, List<String>> dependencyGraph = new LinkedHashMap<>();

        for (JsonNode node : modulesNode) {
            if (node.path("completed").asBoolean(false)
                    || "COMPLETED".equalsIgnoreCase(node.path("status").asText(""))) {
                throw new IllegalArgumentException("AI output cannot mark roadmap modules as completed.");
            }

            Skill resolvedSkill = resolveValidSkill(node, validSkillsByCode, normalizedNameMap);
            String skillCode = resolvedSkill.getCode();
            if (bySkill.containsKey(skillCode)) {
                continue;
            }

            String modTitle = requiredText(node, "title", 200);
            String diffRaw = node.path("difficulty").asText("INTERMEDIATE");
            Difficulty difficulty = Difficulty.parseFlexible(diffRaw);

            int estimatedMinutes = node.path("estimatedMinutes").asInt(60);
            if (estimatedMinutes < 15 || estimatedMinutes > 600) {
                throw new IllegalArgumentException("estimatedMinutes for '" + modTitle + "' must be between 15 and 600.");
            }

            List<String> prereqs = new ArrayList<>();
            for (JsonNode pNode : node.path("prerequisiteSkillCodes")) {
                String ref = pNode.asText("").trim();
                if (ref.isEmpty()) continue;
                Skill prereqSkill = resolveSkillReference(ref, validSkillsByCode, normalizedNameMap);
                if (prereqSkill == null) {
                    throw new IllegalArgumentException("Module '" + modTitle + "' references unknown prerequisite skill: " + ref);
                }
                if (prereqSkill.getCode().equals(skillCode)) {
                    throw new IllegalArgumentException("Module '" + modTitle + "' cannot list itself as a prerequisite.");
                }
                if (!prereqs.contains(prereqSkill.getCode())) {
                    prereqs.add(prereqSkill.getCode());
                }
            }

            String prereqSummary = node.path("prerequisitesSummary").asText("").trim();
            List<String> objectives = parseStringArray(node.path("learningObjectives"), "learningObjectives", modTitle, true);
            List<String> topics = parseStringArray(node.path("learningTopics"), "learningTopics", modTitle, true);
            List<String> exercisePrompts = parseStringArray(node.path("practiceExercises"), "practiceExercises", modTitle, false);
            String practicalAssignment = requiredText(node, "practicalAssignment", 2500);
            List<ValidatedResourceSpec> resources = parseResources(node.path("resources"), modTitle);

            dependencyGraph.put(skillCode, prereqs);
            bySkill.put(skillCode, new ValidatedModuleSpec(
                    skillCode,
                    modTitle,
                    difficulty,
                    estimatedMinutes,
                    prereqs,
                    prereqSummary,
                    objectives,
                    topics,
                    exercisePrompts,
                    practicalAssignment,
                    resources
            ));
        }

        if (bySkill.isEmpty()) {
            throw new IllegalArgumentException("No valid skill modules were extracted from AI roadmap.");
        }

        assertAcyclic(dependencyGraph);
        return new ValidatedRoadmapSpec(title, summary, bySkill);
    }

    /**
     * Validates a prerequisite DAG using 3-color DFS (0 = unvisited, 1 = visiting, 2 = visited).
     */
    public void assertAcyclic(Map<String, List<String>> graph) {
        Map<String, Integer> state = new HashMap<>();
        for (String node : graph.keySet()) {
            if (state.getOrDefault(node, 0) == 0) {
                dfsCheck(node, graph, state);
            }
        }
    }

    private void dfsCheck(String node, Map<String, List<String>> graph, Map<String, Integer> state) {
        state.put(node, 1);
        for (String dep : graph.getOrDefault(node, List.of())) {
            int depState = state.getOrDefault(dep, 0);
            if (depState == 1) {
                throw new IllegalArgumentException("Circular prerequisite dependency detected involving skill: " + dep);
            }
            if (depState == 0) {
                dfsCheck(dep, graph, state);
            }
        }
        state.put(node, 2);
    }

    private Skill resolveValidSkill(JsonNode node,
                                    Map<String, Skill> byCode,
                                    Map<String, Skill> byNormalizedName) {
        String code = node.path("skillCode").asText("").trim();
        String name = node.path("skillName").asText("").trim();
        Skill resolved = resolveSkillReference(code, byCode, byNormalizedName);
        if (resolved == null) {
            resolved = resolveSkillReference(name, byCode, byNormalizedName);
        }
        if (resolved == null) {
            throw new IllegalArgumentException("Roadmap module references unmapped skill: " + (!code.isEmpty() ? code : name));
        }
        return resolved;
    }

    private Skill resolveSkillReference(String ref,
                                        Map<String, Skill> byCode,
                                        Map<String, Skill> byNormalizedName) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        Skill direct = byCode.get(ref);
        if (direct != null) {
            return direct;
        }
        Skill upper = byNormalizedName.get(ref.trim().toUpperCase(Locale.ROOT));
        if (upper != null) {
            return upper;
        }
        return byNormalizedName.get(ref.trim().toLowerCase(Locale.ROOT));
    }

    private List<String> parseStringArray(JsonNode arrayNode, String fieldName, String modTitle, boolean required) {
        List<String> items = new ArrayList<>();
        if (arrayNode.isArray()) {
            for (JsonNode n : arrayNode) {
                String text = n.isTextual() ? n.asText("").trim() : n.path("title").asText(n.asText("")).trim();
                if (!text.isEmpty()) {
                    items.add(text);
                }
            }
        }
        if (required && items.isEmpty()) {
            throw new IllegalArgumentException("Module '" + modTitle + "' must include at least one entry in '" + fieldName + "'.");
        }
        return items;
    }

    private List<ValidatedResourceSpec> parseResources(JsonNode resNode, String modTitle) {
        List<ValidatedResourceSpec> resources = new ArrayList<>();
        if (!resNode.isArray() || resNode.isEmpty()) {
            throw new IllegalArgumentException("Module '" + modTitle + "' must include at least one learning resource.");
        }
        for (JsonNode r : resNode) {
            String title = requiredText(r, "title", 180);
            String desc = r.path("description").asText("Curated technical study resource.").trim();
            String typeRaw = r.path("resourceType").asText("DOCUMENTATION").trim().toUpperCase(Locale.ROOT);
            ResourceType type;
            try {
                type = ResourceType.valueOf(typeRaw.replace('-', '_').replace(' ', '_'));
            } catch (IllegalArgumentException ex) {
                type = ResourceType.DOCUMENTATION;
            }
            String provider = r.path("provider").asText("Official Guide").trim();
            String rawUrl = r.path("url").asText("").trim();
            ResourceUrlVerifier.UrlVerificationResult check = urlVerifier.verifyUrl(rawUrl);
            String contentBody = r.path("contentBody").asText("").trim();
            int mins = Math.max(5, Math.min(240, r.path("estimatedMinutes").asInt(25)));
            resources.add(new ValidatedResourceSpec(
                    title,
                    type,
                    provider,
                    check.safeUrl(),
                    check.verified(),
                    desc,
                    contentBody.isEmpty() ? null : contentBody,
                    mins
            ));
        }
        return resources;
    }

    private String requiredText(JsonNode node, String field, int maxLength) {
        String value = node.path(field).asText("").trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Roadmap field '" + field + "' is required.");
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private String stripCodeFences(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("AI roadmap response was empty.");
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            int lastFence = trimmed.lastIndexOf("```");
            if (lastFence > 0) {
                trimmed = trimmed.substring(0, lastFence);
            }
        }
        return trimmed.trim();
    }
}
