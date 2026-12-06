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
 * Evaluates debugging tasks by checking that required fixes are present
 * and known buggy/forbidden patterns have been removed.
 */
@Component
public class DebuggingEvaluator implements QuestionEvaluator {

    private final ObjectMapper objectMapper;

    public DebuggingEvaluator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public QuestionType supportedType() {
        return QuestionType.DEBUGGING;
    }

    @Override
    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        if (submittedAnswer == null || submittedAnswer.isBlank()) {
            return new EvaluationResult(false, BigDecimal.ZERO, "No fixed code was submitted.");
        }
        try {
            JsonNode config = objectMapper.readTree(question.getEvaluationConfigJson());
            JsonNode rules = config.path("rules");
            JsonNode forbidden = config.path("forbiddenPatterns");

            double earned = 0.0;
            double totalWeight = 0.0;
            List<String> notes = new ArrayList<>();
            boolean allRulesPassed = true;

            for (JsonNode rule : rules) {
                String description = rule.path("description").asText("Fix rule");
                String pattern = rule.path("pattern").asText("");
                double weight = rule.path("weight").asDouble(0.0);
                totalWeight += weight;

                boolean matched = !pattern.isEmpty()
                        && Pattern.compile(pattern, Pattern.DOTALL).matcher(submittedAnswer).find();
                if (matched) {
                    earned += weight;
                    notes.add("[PASS] " + description);
                } else {
                    allRulesPassed = false;
                    notes.add("[MISS] " + description);
                }
            }

            boolean hasForbiddenBug = false;
            for (JsonNode bad : forbidden) {
                String badPattern = bad.asText("");
                if (!badPattern.isEmpty()
                        && Pattern.compile(badPattern, Pattern.DOTALL).matcher(submittedAnswer).find()) {
                    hasForbiddenBug = true;
                    notes.add("[BUG REMAINS] Original buggy pattern still present.");
                }
            }

            if (hasForbiddenBug) {
                earned = Math.max(0.0, earned * 0.5);
                allRulesPassed = false;
            }

            BigDecimal scaledScore = BigDecimal.ZERO;
            if (totalWeight > 0) {
                scaledScore = question.getMaxScore()
                        .multiply(BigDecimal.valueOf(earned / totalWeight))
                        .setScale(2, RoundingMode.HALF_UP);
            }

            String feedback = String.join(" | ", notes);
            if (question.getExplanation() != null && !question.getExplanation().isBlank()) {
                feedback += " — " + question.getExplanation();
            }

            return new EvaluationResult(allRulesPassed && !hasForbiddenBug, scaledScore, feedback);
        } catch (Exception ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Unable to evaluate debugging submission.");
        }
    }

    @Override
    public void validateConfig(String evaluationConfigJson) {
        try {
            JsonNode config = objectMapper.readTree(evaluationConfigJson);
            JsonNode rules = config.path("rules");
            if (!rules.isArray() || rules.isEmpty()) {
                throw new IllegalArgumentException("DEBUGGING requires at least one rule.");
            }
            for (JsonNode rule : rules) {
                String pattern = rule.path("pattern").asText("");
                double weight = rule.path("weight").asDouble(0.0);
                if (pattern.isBlank() || weight <= 0) {
                    throw new IllegalArgumentException("DEBUGGING rule must include non-empty pattern and positive weight.");
                }
                Pattern.compile(pattern, Pattern.DOTALL);
            }
            for (JsonNode bad : config.path("forbiddenPatterns")) {
                String badPat = bad.asText("");
                if (!badPat.isBlank()) {
                    Pattern.compile(badPat, Pattern.DOTALL);
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid DEBUGGING evaluationConfig JSON.", ex);
        }
    }
}
