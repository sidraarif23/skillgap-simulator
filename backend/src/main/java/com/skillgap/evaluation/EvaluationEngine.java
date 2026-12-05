package com.skillgap.evaluation;

import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Dispatches question submissions to the matching QuestionEvaluator strategy.
 */
@Service
public class EvaluationEngine {

    private final Map<QuestionType, QuestionEvaluator> evaluators = new EnumMap<>(QuestionType.class);

    public EvaluationEngine(List<QuestionEvaluator> evaluatorList) {
        for (QuestionEvaluator evaluator : evaluatorList) {
            evaluators.put(evaluator.supportedType(), evaluator);
        }
    }

    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        QuestionEvaluator evaluator = evaluators.get(question.getQuestionType());
        if (evaluator == null) {
            throw new IllegalStateException("No evaluator registered for type: " + question.getQuestionType());
        }
        return evaluator.evaluate(question, submittedAnswer);
    }
}
