package com.skillgap.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Parses and validates structured JSON extracted by AI from a pasted job description,
 * rejecting malformed JSON or empty extractions and deduplicating normalized items.
 */
@Component
public class JobDescriptionValidator {

    private final ObjectMapper objectMapper;

    public JobDescriptionValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record ExtractedJobDescription(
            String jobTitle,
            String companyName,
            String experienceExpectations,
            List<String> requiredSkills,
            List<String> preferredSkills,
            List<String> toolsAndTechnologies,
            List<String> responsibilities
    ) {}

    public ExtractedJobDescription parseAndValidate(String rawJson) {
        String cleaned = stripCodeFences(rawJson);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("AI returned invalid JSON for job description analysis.", ex);
        }

        String jobTitle = root.path("jobTitle").asText("").trim();
        if (jobTitle.isEmpty()) {
            jobTitle = root.path("title").asText("").trim();
        }
        if (jobTitle.isEmpty()) {
            throw new IllegalArgumentException("Extracted job description must include 'jobTitle'.");
        }
        if (jobTitle.length() > 180) {
            jobTitle = jobTitle.substring(0, 180);
        }

        String companyName = root.path("companyName").asText("").trim();
        if ("null".equalsIgnoreCase(companyName) || "unknown".equalsIgnoreCase(companyName) || "not specified".equalsIgnoreCase(companyName)) {
            companyName = "";
        }
        if (companyName.length() > 140) {
            companyName = companyName.substring(0, 140);
        }

        String experience = root.path("experienceExpectations").asText("").trim();
        if ("null".equalsIgnoreCase(experience)) {
            experience = "";
        }
        if (experience.length() > 160) {
            experience = experience.substring(0, 160);
        }

        List<String> requiredSkills = extractUniqueList(root.path("requiredSkills"), 20);
        List<String> preferredSkills = extractUniqueList(root.path("preferredSkills"), 15);
        List<String> tools = extractUniqueList(root.path("toolsAndTechnologies"), 20);
        List<String> responsibilities = extractUniqueList(root.path("responsibilities"), 15);

        // Remove duplicates across required and preferred (preferring required)
        Set<String> reqLower = new HashSet<>();
        for (String r : requiredSkills) {
            reqLower.add(r.toLowerCase(Locale.ROOT));
        }
        preferredSkills = preferredSkills.stream()
                .filter(p -> !reqLower.contains(p.toLowerCase(Locale.ROOT)))
                .toList();

        if (requiredSkills.isEmpty() && preferredSkills.isEmpty()) {
            throw new IllegalArgumentException("Extracted job description must identify at least one required or preferred skill.");
        }

        return new ExtractedJobDescription(
                jobTitle,
                companyName.isEmpty() ? null : companyName,
                experience.isEmpty() ? "Not explicitly specified" : experience,
                requiredSkills,
                preferredSkills,
                tools,
                responsibilities
        );
    }

    private List<String> extractUniqueList(JsonNode arrayNode, int cap) {
        List<String> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (!arrayNode.isArray()) {
            return list;
        }
        for (JsonNode n : arrayNode) {
            String text = n.isTextual() ? n.asText("").trim() : n.path("name").asText("").trim();
            if (text.isEmpty() || text.length() > 140) {
                continue;
            }
            if (seen.add(text.toLowerCase(Locale.ROOT))) {
                list.add(text);
                if (list.size() >= cap) {
                    break;
                }
            }
        }
        return list;
    }

    private String stripCodeFences(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("AI returned an empty response.");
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
