package com.skillgap.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Evaluates multiple-choice / concept-check questions against a predefined correctOption key.
 */
@Component
public class ConceptCheckEvaluator implements QuestionEvaluator {

    private final ObjectMapper objectMapper;

    public ConceptCheckEvaluator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public QuestionType supportedType() {
        return QuestionType.CONCEPT_CHECK;
    }

    @Override
    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        if (submittedAnswer == null || submittedAnswer.isBlank()) {
            return new EvaluationResult(false, BigDecimal.ZERO, "No option selected.");
        }
        try {
            JsonNode config = objectMapper.readTree(question.getEvaluationConfigJson());
            String expected = config.path("correctOption").asText("").trim();
            String actual = submittedAnswer.trim();

            boolean isCorrect = expected.equalsIgnoreCase(actual);
            BigDecimal score = isCorrect ? question.getMaxScore() : BigDecimal.ZERO;

            StringBuilder feedback = new StringBuilder();
            if (isCorrect) {
                feedback.append("Correct (Option ").append(expected).append(").");
            } else {
                feedback.append("Incorrect. You selected Option ").append(actual)
                        .append(", expected Option ").append(expected).append(".");
            }
            if (question.getExplanation() != null && !question.getExplanation().isBlank()) {
                feedback.append(" ").append(question.getExplanation());
            }
            return new EvaluationResult(isCorrect, score, feedback.toString());
        } catch (Exception ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Unable to evaluate question configuration.");
        }
    }

    @Override
    public void validateConfig(String evaluationConfigJson) {
        try {
            JsonNode config = objectMapper.readTree(evaluationConfigJson);
            JsonNode options = config.path("options");
            if (!options.isArray() || options.size() < 2) {
                throw new IllegalArgumentException("CONCEPT_CHECK requires at least 2 options.");
            }
            String correct = config.path("correctOption").asText("").trim();
            if (correct.isEmpty()) {
                throw new IllegalArgumentException("CONCEPT_CHECK requires a non-empty correctOption.");
            }
            boolean foundMatch = false;
            for (JsonNode opt : options) {
                String key = opt.path("key").asText("").trim();
                String text = opt.path("text").asText("").trim();
                if (key.isEmpty() || text.isEmpty()) {
                    throw new IllegalArgumentException("Each CONCEPT_CHECK option must have a key and text.");
                }
                if (key.equalsIgnoreCase(correct)) {
                    foundMatch = true;
                }
            }
            if (!foundMatch) {
                throw new IllegalArgumentException("CONCEPT_CHECK correctOption '" + correct + "' does not match any option key.");
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid CONCEPT_CHECK evaluationConfig JSON.", ex);
        }
    }
}
