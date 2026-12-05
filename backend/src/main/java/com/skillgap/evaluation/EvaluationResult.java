package com.skillgap.evaluation;

import java.math.BigDecimal;

/**
 * Immutable result returned by any QuestionEvaluator.
 */
public record EvaluationResult(
        boolean correct,
        BigDecimal earnedScore,
        String feedback
) {
}
