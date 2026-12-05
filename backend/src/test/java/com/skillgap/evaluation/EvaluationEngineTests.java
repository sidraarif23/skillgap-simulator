package com.skillgap.evaluation;

import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
class EvaluationEngineTests {

    @Autowired
    private EvaluationEngine evaluationEngine;

    @Test
    void conceptCheckScoresExactOptionOnly() {
        Question q = new Question();
        q.setQuestionType(QuestionType.CONCEPT_CHECK);
        q.setMaxScore(BigDecimal.valueOf(10));
        q.setEvaluationConfigJson("{\"correctOption\":\"B\"}");

        EvaluationResult pass = evaluationEngine.evaluate(q, "b");
        assertTrue(pass.correct());
        assertEquals(0, BigDecimal.valueOf(10).compareTo(pass.earnedScore()));

        EvaluationResult fail = evaluationEngine.evaluate(q, "A");
        assertFalse(fail.correct());
        assertEquals(0, BigDecimal.ZERO.compareTo(fail.earnedScore()));
    }

    @Test
    void sqlSandboxAcceptsValidSelectAndBlocksDrop() {
        Question q = new Question();
        q.setQuestionType(QuestionType.SQL_TASK);
        q.setMaxScore(BigDecimal.valueOf(10));
        q.setEvaluationConfigJson("{\"expectedQuery\":\"SELECT name, salary FROM employees WHERE salary > 60000 ORDER BY salary DESC\",\"ordered\":true}");

        EvaluationResult pass = evaluationEngine.evaluate(
                q, "SELECT name, salary FROM employees WHERE salary > 60000 ORDER BY salary DESC;");
        assertTrue(pass.correct(), pass.feedback());
        assertEquals(0, BigDecimal.valueOf(10).compareTo(pass.earnedScore()));

        EvaluationResult blocked = evaluationEngine.evaluate(q, "DROP TABLE employees;");
        assertFalse(blocked.correct());
        assertEquals(0, BigDecimal.ZERO.compareTo(blocked.earnedScore()));
        assertTrue(blocked.feedback().contains("Blocked query"));
    }

    @Test
    void codingRubricAwardsFullAndPartialCredit() {
        Question q = new Question();
        q.setQuestionType(QuestionType.CODING_TASK);
        q.setMaxScore(BigDecimal.valueOf(15));
        q.setEvaluationConfigJson("""
                {
                  "rubric": [
                    {"description": "Null guard", "requiredPatterns": ["text\\\\s*==\\\\s*null"], "points": 5},
                    {"description": "Return count", "requiredPatterns": ["return\\\\s+count\\\\s*;"], "points": 10}
                  ]
                }
                """);

        EvaluationResult full = evaluationEngine.evaluate(q, "if (text == null) return 0; int count = 0; return count;");
        assertTrue(full.correct());
        assertEquals(0, BigDecimal.valueOf(15).compareTo(full.earnedScore()));

        EvaluationResult partial = evaluationEngine.evaluate(q, "if (text == null) return 0;");
        assertFalse(partial.correct());
        assertEquals(0, BigDecimal.valueOf(5).compareTo(partial.earnedScore()));
    }
}
