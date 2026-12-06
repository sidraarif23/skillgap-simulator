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
 * Evaluates CONFIG_COMMAND_TASK submissions (CLI commands, Dockerfiles, YAML, IAM policies, Git workflows)
 * deterministically using rule patterns without executing shell commands on the server.
 */
@Component
public class ConfigCommandTaskEvaluator implements QuestionEvaluator {

    private final ObjectMapper objectMapper;

    public ConfigCommandTaskEvaluator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public QuestionType supportedType() {
        return QuestionType.CONFIG_COMMAND_TASK;
    }

    @Override
    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        if (submittedAnswer == null || submittedAnswer.isBlank()) {
            return new EvaluationResult(false, BigDecimal.ZERO, "No command or configuration was submitted.");
        }

        String trimmed = submittedAnswer.trim();
        try {
            JsonNode config = objectMapper.readTree(question.getEvaluationConfigJson());
            JsonNode rules = config.path("rules");

            double earned = 0.0;
            double totalWeight = 0.0;
            boolean allPassed = true;
            List<String> notes = new ArrayList<>();

            for (JsonNode rule : rules) {
                String description = rule.path("description").asText("Configuration requirement");
                String pattern = rule.path("pattern").asText("");
                double weight = rule.path("weight").asDouble(0.0);
                totalWeight += weight;

                boolean matched = !pattern.isEmpty()
                        && Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                        .matcher(trimmed).find();
                if (matched) {
                    earned += weight;
                    notes.add("[PASS] " + description);
                } else {
                    allPassed = false;
                    notes.add("[MISS] " + description);
                }
            }

            boolean hasForbidden = false;
            for (JsonNode bad : config.path("forbiddenPatterns")) {
                String badPattern = bad.asText("");
                if (!badPattern.isEmpty()
                        && Pattern.compile(badPattern, Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                        .matcher(trimmed).find()) {
                    hasForbidden = true;
                    notes.add("[UNSAFE/INVALID] Disallowed or unsafe flag/pattern detected.");
                }
            }

            if (hasForbidden) {
                earned = Math.max(0.0, earned * 0.5);
                allPassed = false;
            }

            BigDecimal score = BigDecimal.ZERO;
            if (totalWeight > 0) {
                score = question.getMaxScore()
                        .multiply(BigDecimal.valueOf(earned / totalWeight))
                        .setScale(2, RoundingMode.HALF_UP);
            }

            String feedback = String.join(" | ", notes);
            if (question.getExplanation() != null && !question.getExplanation().isBlank()) {
                feedback += " — " + question.getExplanation();
            }

            return new EvaluationResult(allPassed, score, feedback);
        } catch (Exception ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Unable to evaluate configuration/command submission.");
        }
    }

    @Override
    public void validateConfig(String evaluationConfigJson) {
        try {
            JsonNode config = objectMapper.readTree(evaluationConfigJson);
            JsonNode rules = config.path("rules");
            if (!rules.isArray() || rules.isEmpty()) {
                throw new IllegalArgumentException("CONFIG_COMMAND_TASK requires at least one rule.");
            }
            for (JsonNode rule : rules) {
                String pattern = rule.path("pattern").asText("");
                double weight = rule.path("weight").asDouble(0.0);
                if (pattern.isBlank() || weight <= 0) {
                    throw new IllegalArgumentException("CONFIG_COMMAND_TASK rule must include non-empty pattern and positive weight.");
                }
                Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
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
            throw new IllegalArgumentException("Invalid CONFIG_COMMAND_TASK evaluationConfig JSON.", ex);
        }
    }
}
