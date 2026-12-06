package com.skillgap.evaluation;

import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;

/**
 * Strategy interface for deterministic, rule-based question evaluation and config validation.
 * New task types can be added independently by registering a Spring bean implementing this interface.
 */
public interface QuestionEvaluator {

    QuestionType supportedType();

    EvaluationResult evaluate(Question question, String submittedAnswer);

    /**
     * Validates that a question's evaluationConfigJson is structurally sound and safe before persistence.
     * Throws IllegalArgumentException if invalid.
     */
    void validateConfig(String evaluationConfigJson);
}
