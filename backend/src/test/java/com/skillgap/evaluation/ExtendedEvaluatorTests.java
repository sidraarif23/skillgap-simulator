package com.skillgap.evaluation;

import com.skillgap.model.Question;
import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
class ExtendedEvaluatorTests {

    @Autowired
    private EvaluationEngine evaluationEngine;

    @Test
    void scenarioTaskEvaluatorScoresReasoningAndPenalizesAntiPatterns() {
        Question q = new Question();
        q.setQuestionType(QuestionType.SCENARIO_TASK);
        q.setDifficulty(Difficulty.INTERMEDIATE);
        q.setMaxScore(BigDecimal.valueOf(10.00));
        q.setExplanation("Use observability metrics, circuit breakers, and regression alerts.");
        q.setEvaluationConfigJson("""
                {
                  "minWords": 10,
                  "rubric": [
                    {"description": "Inspect telemetry logs and metrics", "requiredPatterns": ["(?i)(log|metric|trace)"], "points": 5},
                    {"description": "Apply circuit breaker or timeout mitigation", "requiredPatterns": ["(?i)(circuit|timeout|rollback)"], "points": 5}
                  ],
                  "forbiddenPatterns": ["(?i)(ignore the error)"]
                }
                """);

        evaluationEngine.validateQuestionConfig(QuestionType.SCENARIO_TASK, q.getEvaluationConfigJson());

        EvaluationResult tooShort = evaluationEngine.evaluate(q, "check logs");
        assertFalse(tooShort.correct());
        assertEquals(0, BigDecimal.ZERO.compareTo(tooShort.earnedScore()));

        EvaluationResult strong = evaluationEngine.evaluate(
                q,
                "First I inspect service logs and latency metrics, then apply a strict timeout and circuit breaker before rolling out a fix."
        );
        assertTrue(strong.correct());
        assertEquals(0, BigDecimal.valueOf(10.00).compareTo(strong.earnedScore()));

        EvaluationResult unsafe = evaluationEngine.evaluate(
                q,
                "I inspect logs and apply a timeout but if it keeps failing we ignore the error during peak hours."
        );
        assertFalse(unsafe.correct());
        assertTrue(unsafe.earnedScore().compareTo(BigDecimal.valueOf(10.00)) < 0);
    }

    @Test
    void configCommandTaskEvaluatorScoresLeastPrivilegeAndBlocksUnsafeFlags() {
        Question q = new Question();
        q.setQuestionType(QuestionType.CONFIG_COMMAND_TASK);
        q.setDifficulty(Difficulty.ADVANCED);
        q.setMaxScore(BigDecimal.valueOf(10.00));
        q.setExplanation("Always run containers as non-root with health checks.");
        q.setEvaluationConfigJson("""
                {
                  "rules": [
                    {"description": "Set non-root user", "pattern": "(?i)USER\\\\s+appuser|runAsNonRoot", "weight": 5},
                    {"description": "Configure health check", "pattern": "(?i)HEALTHCHECK|readinessProbe", "weight": 5}
                  ],
                  "forbiddenPatterns": ["(?i)chmod\\\\s+777"]
                }
                """);

        evaluationEngine.validateQuestionConfig(QuestionType.CONFIG_COMMAND_TASK, q.getEvaluationConfigJson());

        EvaluationResult valid = evaluationEngine.evaluate(q, "USER appuser\nHEALTHCHECK CMD curl -f http://localhost:8080/health");
        assertTrue(valid.correct());
        assertEquals(0, BigDecimal.valueOf(10.00).compareTo(valid.earnedScore()));

        EvaluationResult unsafe = evaluationEngine.evaluate(q, "RUN chmod 777 /app\nUSER appuser\nHEALTHCHECK CMD true");
        assertFalse(unsafe.correct());
        assertTrue(unsafe.feedback().contains("[UNSAFE/INVALID]"));
    }

    @Test
    void validateQuestionConfigRejectsUnsafeSqlAndInvalidSchemas() {
        assertThrows(IllegalArgumentException.class, () ->
                evaluationEngine.validateQuestionConfig(
                        QuestionType.SQL_TASK,
                        "{\"expectedQuery\":\"DROP TABLE employees\",\"ordered\":true}"
                ));

        assertThrows(IllegalArgumentException.class, () ->
                evaluationEngine.validateQuestionConfig(
                        QuestionType.SQL_TASK,
                        "{\"expectedQuery\":\"SELECT non_existent_col FROM employees\",\"ordered\":true}"
                ));

        assertDoesNotThrow(() ->
                evaluationEngine.validateQuestionConfig(
                        QuestionType.SQL_TASK,
                        "{\"expectedQuery\":\"SELECT name, salary FROM employees ORDER BY salary DESC\",\"ordered\":true}"
                ));

        assertThrows(IllegalArgumentException.class, () ->
                evaluationEngine.validateQuestionConfig(
                        QuestionType.CONCEPT_CHECK,
                        "{\"options\":[{\"key\":\"A\",\"text\":\"Only one\"}],\"correctOption\":\"Z\"}"
                ));

        assertThrows(IllegalArgumentException.class, () ->
                evaluationEngine.validateQuestionConfig(
                        QuestionType.SCENARIO_TASK,
                        "{\"rubric\":[{\"description\":\"bad regex\",\"requiredPatterns\":[\"[unclosed\"],\"points\":5}]}"
                ));
    }
}
