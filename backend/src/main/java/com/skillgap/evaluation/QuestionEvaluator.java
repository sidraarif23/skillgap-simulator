package com.skillgap.evaluation;

import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;

/**
 * Strategy interface for deterministic, rule-based question evaluation.
 */
public interface QuestionEvaluator {

    QuestionType supportedType();

    EvaluationResult evaluate(Question question, String submittedAnswer);
}
