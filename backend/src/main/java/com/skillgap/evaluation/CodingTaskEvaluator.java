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
 * Evaluates Java coding tasks using a deterministic, rule-based rubric
 * without executing arbitrary user-submitted Java code.
 */
@Component
public class CodingTaskEvaluator implements QuestionEvaluator {

    private final ObjectMapper objectMapper;

    public CodingTaskEvaluator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public QuestionType supportedType() {
        return QuestionType.CODING_TASK;
    }

    @Override
    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        if (submittedAnswer == null || submittedAnswer.isBlank()) {
            return new EvaluationResult(false, BigDecimal.ZERO, "No Java solution submitted.");
        }

        // Guard against submitting unmodified starter placeholder comments only
        String strippedComments = submittedAnswer
                .replaceAll("//.*", "")
                .replaceAll("/\\*.*?\\*/", "")
                .trim();

        try {
            JsonNode config = objectMapper.readTree(question.getEvaluationConfigJson());
            JsonNode rubric = config.path("rubric");

            double earnedPoints = 0.0;
            double totalPoints = 0.0;
            boolean allPassed = true;
            List<String> details = new ArrayList<>();

            for (JsonNode item : rubric) {
                String description = item.path("description").asText("Criterion");
                double points = item.path("points").asDouble(0.0);
                totalPoints += points;

                boolean itemPassed = true;
                for (JsonNode patNode : item.path("requiredPatterns")) {
                    String regex = patNode.asText("");
                    if (!regex.isEmpty()
                            && !Pattern.compile(regex, Pattern.DOTALL).matcher(strippedComments).find()) {
                        itemPassed = false;
                        break;
                    }
                }

                if (itemPassed) {
                    earnedPoints += points;
                    details.add("[PASS] " + description + " (+" + (int) points + ")");
                } else {
                    allPassed = false;
                    details.add("[MISS] " + description + " (0/" + (int) points + ")");
                }
            }

            BigDecimal score = BigDecimal.ZERO;
            if (totalPoints > 0) {
                score = question.getMaxScore()
                        .multiply(BigDecimal.valueOf(earnedPoints / totalPoints))
                        .setScale(2, RoundingMode.HALF_UP);
            }

            String feedback = String.join(" | ", details);
            if (question.getExplanation() != null && !question.getExplanation().isBlank()) {
                feedback += " — " + question.getExplanation();
            }

            return new EvaluationResult(allPassed, score, feedback);
        } catch (Exception ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Unable to evaluate coding rubric.");
        }
    }

    @Override
    public void validateConfig(String evaluationConfigJson) {
        try {
            JsonNode config = objectMapper.readTree(evaluationConfigJson);
            JsonNode rubric = config.path("rubric");
            if (!rubric.isArray() || rubric.isEmpty()) {
                throw new IllegalArgumentException("CODING_TASK requires a non-empty rubric.");
            }
            for (JsonNode item : rubric) {
                double points = item.path("points").asDouble(0.0);
                JsonNode patterns = item.path("requiredPatterns");
                if (points <= 0 || !patterns.isArray() || patterns.isEmpty()) {
                    throw new IllegalArgumentException("CODING_TASK rubric criterion must have positive points and requiredPatterns.");
                }
                for (JsonNode patNode : patterns) {
                    String regex = patNode.asText("");
                    if (regex.isBlank()) {
                        throw new IllegalArgumentException("CODING_TASK requiredPattern cannot be blank.");
                    }
                    Pattern.compile(regex, Pattern.DOTALL);
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid CODING_TASK evaluationConfig JSON.", ex);
        }
    }
}
