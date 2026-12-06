package com.skillgap.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Evaluates SCENARIO_TASK submissions deterministically using structured rubric criteria
 * (case-insensitive concept/keyword patterns, minimum reasoning depth, and anti-pattern checks).
 */
@Component
public class ScenarioTaskEvaluator implements QuestionEvaluator {

    private final ObjectMapper objectMapper;

    public ScenarioTaskEvaluator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public QuestionType supportedType() {
        return QuestionType.SCENARIO_TASK;
    }

    @Override
    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        if (submittedAnswer == null || submittedAnswer.isBlank()) {
            return new EvaluationResult(false, BigDecimal.ZERO, "No scenario response was submitted.");
        }

        String trimmed = submittedAnswer.trim();
        try {
            JsonNode config = objectMapper.readTree(question.getEvaluationConfigJson());
            int minWords = config.path("minWords").asInt(5);
            String[] words = trimmed.split("\\s+");
            if (words.length < minWords) {
                return new EvaluationResult(
                        false,
                        BigDecimal.ZERO,
                        "Response is too brief (" + words.length + " words). Provide at least " + minWords + " words explaining your reasoning."
                );
            }

            JsonNode rubric = config.path("rubric");
            double earnedPoints = 0.0;
            double totalPoints = 0.0;
            boolean allPassed = true;
            List<String> notes = new ArrayList<>();

            for (JsonNode item : rubric) {
                String description = item.path("description").asText("Key consideration");
                double points = item.path("points").asDouble(0.0);
                totalPoints += points;

                boolean itemPassed = true;
                for (JsonNode patNode : item.path("requiredPatterns")) {
                    String regex = patNode.asText("");
                    if (!regex.isEmpty()
                            && !Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                            .matcher(trimmed).find()) {
                        itemPassed = false;
                        break;
                    }
                }

                if (itemPassed) {
                    earnedPoints += points;
                    notes.add("[PASS] " + description + " (+" + (int) points + ")");
                } else {
                    allPassed = false;
                    notes.add("[MISS] " + description + " (0/" + (int) points + ")");
                }
            }

            boolean hasAntiPattern = false;
            for (JsonNode bad : config.path("forbiddenPatterns")) {
                String badPattern = bad.asText("");
                if (!badPattern.isEmpty()
                        && Pattern.compile(badPattern, Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                        .matcher(trimmed).find()) {
                    hasAntiPattern = true;
                    notes.add("[ANTI-PATTERN] Response includes an unsafe or discouraged practice.");
                }
            }
            if (hasAntiPattern) {
                earnedPoints = Math.max(0.0, earnedPoints * 0.5);
                allPassed = false;
            }

            BigDecimal score = BigDecimal.ZERO;
            if (totalPoints > 0) {
                score = question.getMaxScore()
                        .multiply(BigDecimal.valueOf(earnedPoints / totalPoints))
                        .setScale(2, RoundingMode.HALF_UP);
            }

            String feedback = String.join(" | ", notes);
            if (question.getExplanation() != null && !question.getExplanation().isBlank()) {
                feedback += " — " + question.getExplanation();
            }

            return new EvaluationResult(allPassed, score, feedback);
        } catch (Exception ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Unable to evaluate scenario rubric.");
        }
    }

    @Override
    public void validateConfig(String evaluationConfigJson) {
        try {
            JsonNode config = objectMapper.readTree(evaluationConfigJson);
            JsonNode rubric = config.path("rubric");
            if (!rubric.isArray() || rubric.isEmpty()) {
                throw new IllegalArgumentException("SCENARIO_TASK requires a non-empty rubric.");
            }
            for (JsonNode item : rubric) {
                double points = item.path("points").asDouble(0.0);
                JsonNode patterns = item.path("requiredPatterns");
                if (points <= 0 || !patterns.isArray() || patterns.isEmpty()) {
                    throw new IllegalArgumentException("SCENARIO_TASK rubric criterion must have positive points and requiredPatterns.");
                }
                for (JsonNode patNode : patterns) {
                    String regex = patNode.asText("");
                    if (regex.isBlank()) {
                        throw new IllegalArgumentException("SCENARIO_TASK requiredPattern cannot be blank.");
                    }
                    Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
                }
            }
            for (JsonNode bad : config.path("forbiddenPatterns")) {
                String badPat = bad.asText("");
                if (!badPat.isBlank()) {
                    Pattern.compile(badPat, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid SCENARIO_TASK evaluationConfig JSON.", ex);
        }
    }
}
