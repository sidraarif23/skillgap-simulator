package com.skillgap.evaluation;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Isolated read-only H2 SQL sandbox used exclusively to evaluate SQL_TASK submissions.
 * Never connects to the main application database.
 */
@Service
public class SqlSandboxService {

    private static final Pattern FORBIDDEN_SQL = Pattern.compile(
            "\\b(INSERT|UPDATE|DELETE|DROP|ALTER|TRUNCATE|CREATE|REPLACE|MERGE|CALL|EXEC|GRANT|REVOKE|SET|SHOW|EXPLAIN|CSVREAD|CSVWRITE|FILE_READ|FILE_WRITE|RUNSCRIPT|LINK_SCHEMA|DATABASE_PATH|FT_INIT)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private DataSource sandboxDataSource;

    @PostConstruct
    public void initSandbox() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.h2.Driver");
        ds.setUrl("jdbc:h2:mem:sql_sandbox;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUsername("sa");
        ds.setPassword("");
        this.sandboxDataSource = ds;

        try (Connection conn = ds.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS departments (
                        id INT PRIMARY KEY,
                        name VARCHAR(80) NOT NULL,
                        location VARCHAR(80) NOT NULL
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS employees (
                        id INT PRIMARY KEY,
                        name VARCHAR(80) NOT NULL,
                        department_id INT NOT NULL,
                        salary DECIMAL(10,2) NOT NULL,
                        hire_year INT NOT NULL
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS projects (
                        id INT PRIMARY KEY,
                        title VARCHAR(100) NOT NULL,
                        department_id INT NOT NULL,
                        budget DECIMAL(12,2) NOT NULL
                    )
                    """);

            // Seed deterministic sample data (idempotent)
            stmt.execute("DELETE FROM projects");
            stmt.execute("DELETE FROM employees");
            stmt.execute("DELETE FROM departments");

            stmt.execute("""
                    INSERT INTO departments (id, name, location) VALUES
                    (1, 'Engineering', 'Bengaluru'),
                    (2, 'Product', 'Hyderabad'),
                    (3, 'Analytics', 'Pune'),
                    (4, 'HR', 'Chennai')
                    """);

            stmt.execute("""
                    INSERT INTO employees (id, name, department_id, salary, hire_year) VALUES
                    (101, 'Aarav', 1, 75000.00, 2023),
                    (102, 'Diya', 1, 85000.00, 2024),
                    (103, 'Karthik', 1, 58000.00, 2022),
                    (104, 'Meera', 2, 68000.00, 2023),
                    (105, 'Rohan', 3, 62000.00, 2021),
                    (106, 'Sneha', 3, 54000.00, 2024),
                    (107, 'Vikram', 4, 48000.00, 2022)
                    """);

            stmt.execute("""
                    INSERT INTO projects (id, title, department_id, budget) VALUES
                    (201, 'Core API Gateway', 1, 150000.00),
                    (202, 'Query Optimizer', 1, 120000.00),
                    (203, 'Onboarding Portal', 2, 80000.00),
                    (204, 'Skill Matrix BI', 3, 95000.00)
                    """);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to initialize SQL sandbox schema", ex);
        }
    }

    /**
     * Validates that a student SQL query is a single read-only SELECT statement
     * and executes it inside the isolated sandbox.
     */
    public QueryTableResult executeReadOnlySelect(String rawSql) throws SQLException {
        String cleaned = stripCommentsAndTrailingSemicolon(rawSql);
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("SQL query cannot be empty.");
        }
        if (cleaned.contains(";")) {
            throw new IllegalArgumentException("Only a single SELECT statement is allowed.");
        }
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if (!upper.startsWith("SELECT") && !upper.startsWith("WITH")) {
            throw new IllegalArgumentException("Only SELECT queries are permitted in the SQL sandbox.");
        }
        if (FORBIDDEN_SQL.matcher(cleaned).find()) {
            throw new IllegalArgumentException("Modifying or DDL statements are blocked in the read-only sandbox.");
        }

        try (Connection conn = sandboxDataSource.getConnection()) {
            conn.setReadOnly(true);
            try (Statement stmt = conn.createStatement()) {
                stmt.setQueryTimeout(3);
                stmt.setMaxRows(200);
                try (ResultSet rs = stmt.executeQuery(cleaned)) {
                    ResultSetMetaData meta = rs.getMetaData();
                    int colCount = meta.getColumnCount();
                    List<String> columns = new ArrayList<>();
                    for (int i = 1; i <= colCount; i++) {
                        columns.add(meta.getColumnLabel(i).toLowerCase(Locale.ROOT));
                    }

                    List<List<String>> rows = new ArrayList<>();
                    while (rs.next()) {
                        List<String> row = new ArrayList<>();
                        for (int i = 1; i <= colCount; i++) {
                            row.add(normalizeValue(rs.getObject(i)));
                        }
                        rows.add(row);
                    }
                    return new QueryTableResult(columns, rows);
                }
            }
        }
    }

    /**
     * Returns schema description for display in the Assessment UI so students know table names and columns.
     */
    public Map<String, Object> getSchemaSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("tables", List.of(
                Map.of("name", "departments", "columns", List.of("id (INT)", "name (VARCHAR)", "location (VARCHAR)")),
                Map.of("name", "employees", "columns", List.of("id (INT)", "name (VARCHAR)", "department_id (INT)", "salary (DECIMAL)", "hire_year (INT)")),
                Map.of("name", "projects", "columns", List.of("id (INT)", "title (VARCHAR)", "department_id (INT)", "budget (DECIMAL)"))
        ));
        return summary;
    }

    private String stripCommentsAndTrailingSemicolon(String sql) {
        if (sql == null) {
            return "";
        }
        String withoutLineComments = sql.replaceAll("--[^\\r\\n]*", "");
        String withoutBlockComments = withoutLineComments.replaceAll("/\\*.*?\\*/", "");
        String trimmed = withoutBlockComments.trim();
        while (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    private String normalizeValue(Object val) {
        if (val == null) {
            return "NULL";
        }
        if (val instanceof BigDecimal bd) {
            return bd.stripTrailingZeros().toPlainString();
        }
        if (val instanceof Double d) {
            return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
        }
        if (val instanceof Float f) {
            return BigDecimal.valueOf(f).stripTrailingZeros().toPlainString();
        }
        return String.valueOf(val).trim();
    }

    public record QueryTableResult(List<String> columns, List<List<String>> rows) {
    }
}
