package com.skillgap.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.evaluation.EvaluationEngine;
import com.skillgap.model.Skill;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionType;
import com.skillgap.repository.QuestionRepository;
import com.skillgap.service.RoleService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Parses and strictly validates structured AI-generated assessment questions
 * before persistence, rejecting duplicates, unsafe configs, and invalid evaluators.
 */
@Component
public class QuestionGenerationValidator {

    private final ObjectMapper objectMapper;
    private final EvaluationEngine evaluationEngine;
    private final QuestionRepository questionRepository;

    public QuestionGenerationValidator(ObjectMapper objectMapper,
                                       EvaluationEngine evaluationEngine,
                                       QuestionRepository questionRepository) {
        this.objectMapper = objectMapper;
        this.evaluationEngine = evaluationEngine;
        this.questionRepository = questionRepository;
    }

    public record ValidatedQuestion(
            String title,
            String normalizedTitle,
            String prompt,
            String instructions,
            String hints,
            QuestionType questionType,
            Difficulty difficulty,
            String starterCode,
            String evaluationConfigJson,
            BigDecimal maxScore,
            String explanation
    ) {}

    public List<ValidatedQuestion> parseAndValidate(String rawJson,
                                                    Skill skill,
                                                    List<QuestionType> allowedTypes,
                                                    Difficulty requestedDifficulty,
                                                    int expectedCount) {
        String cleaned = stripCodeFences(rawJson);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("AI returned invalid JSON for assessment questions.", ex);
        }

        JsonNode questionsNode = root.isArray() ? root : root.path("questions");
        if (!questionsNode.isArray() || questionsNode.isEmpty()) {
            throw new IllegalArgumentException("AI response must include a non-empty 'questions' array.");
        }

        List<ValidatedQuestion> validated = new ArrayList<>();
        Set<String> seenTitles = new HashSet<>();

        for (JsonNode node : questionsNode) {
            if (validated.size() >= expectedCount) {
                break;
            }
            ValidatedQuestion item = validateSingleNode(node, skill, allowedTypes, requestedDifficulty, seenTitles);
            validated.add(item);
        }

        if (validated.isEmpty()) {
            throw new IllegalArgumentException("No valid questions were extracted from AI output.");
        }
        return validated;
    }

    private ValidatedQuestion validateSingleNode(JsonNode node,
                                                 Skill skill,
                                                 List<QuestionType> allowedTypes,
                                                 Difficulty requestedDifficulty,
                                                 Set<String> seenTitles) {
        String title = requiredText(node, "title", 180);
        String normalizedTitle = RoleService.normalizeTitle(title);
        if (normalizedTitle.isBlank()) {
            throw new IllegalArgumentException("Question title cannot be blank.");
        }
        if (!seenTitles.add(normalizedTitle)) {
            throw new IllegalArgumentException("Duplicate generated question title in batch: " + title);
        }
        if (questionRepository.existsBySkillIdAndNormalizedTitle(skill.getId(), normalizedTitle)) {
            throw new IllegalArgumentException("Question already exists for skill " + skill.getName() + ": " + title);
        }

        String prompt = requiredText(node, "prompt", 4000);
        String instructions = node.path("instructions").asText("").trim();
        if (instructions.isEmpty()) {
            instructions = "Read the prompt carefully and provide a complete, practical solution matching all criteria.";
        }
        String hints = node.path("hints").asText("").trim();
        String explanation = requiredText(node, "explanation", 2500);

        QuestionType questionType = parseQuestionType(node.path("questionType").asText(""));
        if (allowedTypes != null && !allowedTypes.isEmpty() && !allowedTypes.contains(questionType)) {
            throw new IllegalArgumentException(
                    "QuestionType " + questionType + " is not appropriate for skill " + skill.getName() + ". Allowed: " + allowedTypes
            );
        }

        String diffRaw = node.path("difficulty").asText("");
        Difficulty difficulty = diffRaw.isBlank() ? requestedDifficulty : Difficulty.parseFlexible(diffRaw);

        BigDecimal maxScore = BigDecimal.valueOf(10.00);
        if (node.hasNonNull("maxScore") && node.path("maxScore").isNumber()) {
            BigDecimal parsed = BigDecimal.valueOf(node.path("maxScore").asDouble()).setScale(2, RoundingMode.HALF_UP);
            if (parsed.compareTo(BigDecimal.ONE) < 0 || parsed.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new IllegalArgumentException("maxScore must be between 1 and 100.");
            }
            maxScore = parsed;
        }

        String starterCode = node.path("starterCode").asText("");
        JsonNode evalNode = node.path("evaluationConfig");
        if (evalNode.isMissingNode() || evalNode.isNull()) {
            throw new IllegalArgumentException("Question '" + title + "' is missing evaluationConfig.");
        }

        String evalConfigJson;
        try {
            evalConfigJson = evalNode.isTextual() ? evalNode.asText() : objectMapper.writeValueAsString(evalNode);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Unable to serialize evaluationConfig for '" + title + "'.", ex);
        }

        evaluationEngine.validateQuestionConfig(questionType, evalConfigJson);

        return new ValidatedQuestion(
                title,
                normalizedTitle,
                prompt,
                instructions,
                hints,
                questionType,
                difficulty,
                starterCode,
                evalConfigJson,
                maxScore,
                explanation
        );
    }

    private QuestionType parseQuestionType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("questionType is required.");
        }
        try {
            return QuestionType.valueOf(raw.trim().toUpperCase().replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unsupported questionType: " + raw);
        }
    }

    private String requiredText(JsonNode node, String field, int maxLength) {
        String value = node.path(field).asText("").trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Question field '" + field + "' is required.");
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private String stripCodeFences(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("AI response was empty.");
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
