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
}
