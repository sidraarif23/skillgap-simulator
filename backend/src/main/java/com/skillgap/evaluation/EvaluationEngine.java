package com.skillgap.evaluation;

import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Dispatches question submissions and config validations to the matching QuestionEvaluator strategy.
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
        QuestionEvaluator evaluator = getRequiredEvaluator(question.getQuestionType());
        return evaluator.evaluate(question, submittedAnswer);
    }

    public void validateQuestionConfig(QuestionType type, String evaluationConfigJson) {
        QuestionEvaluator evaluator = getRequiredEvaluator(type);
        evaluator.validateConfig(evaluationConfigJson);
    }

    private QuestionEvaluator getRequiredEvaluator(QuestionType type) {
        QuestionEvaluator evaluator = evaluators.get(type);
        if (evaluator == null) {
            throw new IllegalStateException("No evaluator registered for type: " + type);
        }
        return evaluator;
    }
}
