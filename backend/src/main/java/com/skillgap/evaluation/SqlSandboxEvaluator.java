package com.skillgap.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.model.Question;
import com.skillgap.model.enums.QuestionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Evaluates SQL_TASK submissions by running both the student's SELECT query
 * and the reference query inside the isolated read-only SQL sandbox.
 */
@Component
public class SqlSandboxEvaluator implements QuestionEvaluator {

    private final SqlSandboxService sandboxService;
    private final ObjectMapper objectMapper;

    public SqlSandboxEvaluator(SqlSandboxService sandboxService, ObjectMapper objectMapper) {
        this.sandboxService = sandboxService;
        this.objectMapper = objectMapper;
    }

    @Override
    public QuestionType supportedType() {
        return QuestionType.SQL_TASK;
    }

    @Override
    public EvaluationResult evaluate(Question question, String submittedAnswer) {
        if (submittedAnswer == null || submittedAnswer.isBlank()) {
            return new EvaluationResult(false, BigDecimal.ZERO, "No SQL query was submitted.");
        }

        try {
            JsonNode config = objectMapper.readTree(question.getEvaluationConfigJson());
            String expectedSql = config.path("expectedQuery").asText("");
            boolean ordered = config.path("ordered").asBoolean(true);

            SqlSandboxService.QueryTableResult expected = sandboxService.executeReadOnlySelect(expectedSql);
            SqlSandboxService.QueryTableResult actual = sandboxService.executeReadOnlySelect(submittedAnswer);

            boolean columnsMatch = expected.columns().equals(actual.columns());
            boolean rowsMatch = compareRows(expected.rows(), actual.rows(), ordered);

            if (columnsMatch && rowsMatch) {
                String msg = "Query matched expected output (" + actual.rows().size() + " rows, columns "
                        + actual.columns() + ").";
                if (question.getExplanation() != null && !question.getExplanation().isBlank()) {
                    msg += " " + question.getExplanation();
                }
                return new EvaluationResult(true, question.getMaxScore(), msg);
            }

            // Award partial credit when the query runs cleanly and returns matching columns or row count
            BigDecimal partial = BigDecimal.ZERO;
            StringBuilder reason = new StringBuilder();
            if (!columnsMatch) {
                reason.append("Column mismatch: expected ").append(expected.columns())
                        .append(" but got ").append(actual.columns()).append(". ");
            } else {
                partial = question.getMaxScore().multiply(BigDecimal.valueOf(0.40)).setScale(2, RoundingMode.HALF_UP);
                reason.append("Columns match ").append(actual.columns()).append(", ");
            }

            if (!rowsMatch) {
                reason.append("Row output differs (expected ").append(expected.rows().size())
                        .append(" rows, got ").append(actual.rows().size()).append(" rows).");
            }
            return new EvaluationResult(false, partial, reason.toString().trim());
        } catch (IllegalArgumentException ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Blocked query: " + ex.getMessage());
        } catch (SQLException ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "SQL syntax/execution error: " + ex.getMessage());
        } catch (Exception ex) {
            return new EvaluationResult(false, BigDecimal.ZERO, "Unable to evaluate SQL submission.");
        }
    }

    private boolean compareRows(List<List<String>> expected, List<List<String>> actual, boolean ordered) {
        if (expected.size() != actual.size()) {
            return false;
        }
        if (ordered) {
            return expected.equals(actual);
        }
        List<List<String>> sortedExpected = new ArrayList<>(expected);
        List<List<String>> sortedActual = new ArrayList<>(actual);
        Comparator<List<String>> rowCmp = Comparator.comparing(Object::toString);
        sortedExpected.sort(rowCmp);
        sortedActual.sort(rowCmp);
        return sortedExpected.equals(sortedActual);
    }

    @Override
    public void validateConfig(String evaluationConfigJson) {
        try {
            JsonNode config = objectMapper.readTree(evaluationConfigJson);
            String expectedSql = config.path("expectedQuery").asText("").trim();
            if (expectedSql.isEmpty()) {
                throw new IllegalArgumentException("SQL_TASK requires a non-empty expectedQuery.");
            }
            sandboxService.executeReadOnlySelect(expectedSql);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid SQL_TASK expectedQuery against read-only sandbox: " + ex.getMessage(), ex);
        }
    }
}
