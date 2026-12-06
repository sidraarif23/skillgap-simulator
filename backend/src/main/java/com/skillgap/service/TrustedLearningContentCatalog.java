package com.skillgap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillgap.model.JobRole;
import com.skillgap.model.Skill;
import com.skillgap.model.enums.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * Curates verified external learning resources, rich in-app explanations/examples,
 * interactive rubric-graded exercises, and structured mini-projects tailored by skill & role.
 */
@Component
public class TrustedLearningContentCatalog {

    private final ResourceUrlVerifier urlVerifier;
    private final ObjectMapper objectMapper;

    public TrustedLearningContentCatalog(ResourceUrlVerifier urlVerifier, ObjectMapper objectMapper) {
        this.urlVerifier = urlVerifier;
        this.objectMapper = objectMapper;
    }

    public record ResourceBlueprint(
            String title,
            ResourceType resourceType,
            String provider,
            String url,
            boolean urlVerified,
            String description,
            String contentBody,
            int estimatedMinutes
    ) {}

    public record ExerciseBlueprint(
            String title,
            String prompt,
            String instructions,
            String hints,
            QuestionType questionType,
            Difficulty difficulty,
            String starterCode,
            String evaluationConfigJson,
            BigDecimal maxScore,
            String explanation
    ) {}

    public record ProjectCriterionSpec(
            String description,
            List<String> requiredPatterns,
            int points
    ) {}

    public record MiniProjectBlueprint(
            String title,
            String problemStatement,
            List<String> requirements,
            List<String> expectedDeliverables,
            List<ProjectCriterionSpec> evaluationCriteria,
            String hints,
            BigDecimal maxScore
    ) {}

    public List<ResourceBlueprint> buildResourcesForSkill(JobRole role, Skill skill, ProficiencyStatus status) {
        String hay = domainKey(skill);
        List<ResourceBlueprint> list = new ArrayList<>();

        // 1. Written Explanation (in-app deep guide)
        list.add(new ResourceBlueprint(
                skill.getName() + " — Core Mechanics & Mental Model",
                ResourceType.WRITTEN_EXPLANATION,
                "SkillGap Study Guide",
                "",
                false,
                "In-app deep explanation tailored for " + role.getTitle() + " (" + status.name().replace('_', ' ') + ").",
                buildWrittenExplanation(role, skill, hay, status),
                20
        ));

        // 2. Concept Summary (quick checklist)
        list.add(new ResourceBlueprint(
                skill.getName() + " — Concept Summary & Pitfalls",
                ResourceType.CONCEPT_SUMMARY,
                "SkillGap Quick Reference",
                "",
                false,
                "Concise summary of principles, edge cases, and verification checks.",
                buildConceptSummary(role, skill, hay),
                10
        ));

        // 3. Code / Command Example
        list.add(new ResourceBlueprint(
                skill.getName() + " — Annotated Practical Example",
                ResourceType.CODE_EXAMPLE,
                "SkillGap Code Lab",
                "",
                false,
                "Production-style annotated example you can adapt directly into your exercises.",
                buildCodeExample(skill, hay),
                15
        ));

        // 4. Verified External Official Documentation + Trusted Tutorial/Video Hub
        for (ExternalLinkSpec ext : pickTrustedExternalLinks(hay)) {
            ResourceUrlVerifier.UrlVerificationResult check = urlVerifier.verifyUrl(ext.url());
            if (!check.safeUrl().isBlank()) {
                list.add(new ResourceBlueprint(
                        ext.title(),
                        ext.type(),
                        ext.provider(),
                        check.safeUrl(),
                        check.verified(),
                        ext.description(),
                        null,
                        ext.minutes()
                ));
            }
        }

        return list;
    }

    public List<ExerciseBlueprint> buildInteractiveExercises(JobRole role, Skill skill, Difficulty difficulty) {
        String hay = domainKey(skill);
        String code = skill.getCode() == null ? "" : skill.getCode().toLowerCase(Locale.ROOT);
        if (containsAny(hay, "sql", "postgres", "mysql", "database", "relational")) {
            return buildSqlExercises(skill, difficulty);
        }
        if ("java_fundamentals".equals(code)) {
            return buildJavaExercises(skill, difficulty);
        }
        if (containsAny(hay, "oop", "inheritance", "polymorphism")) {
            return buildOopExercises(skill, difficulty);
        }
        if (containsAny(hay, "java", "spring")) {
            return buildJavaExercises(skill, difficulty);
        }
        if (containsAny(hay, "machine learning", "scikit", "deep learning", "model evaluation", "statistics")) {
            return buildMachineLearningExercises(skill, difficulty);
        }
        if (containsAny(hay, "python", "pandas", "data preprocessing")) {
            return buildPythonExercises(skill, difficulty);
        }
        if (containsAny(hay, "network", "dns", "http", "tcp", "linux", "docker", "kubernetes", "cloud", "devops", "security", "iam")) {
            return buildNetworkingAndInfraExercises(role, skill, difficulty);
        }
        return buildGeneralEngineeringExercises(role, skill, difficulty);
    }

    public MiniProjectBlueprint buildMiniProject(JobRole role, Skill skill, Difficulty difficulty) {
        String hay = domainKey(skill);
        if (containsAny(hay, "sql", "postgres", "mysql", "database")) {
            return new MiniProjectBlueprint(
                    "Department Payroll & Project Analytics Report",
                    "As a " + role.getTitle() + ", design an analytical SQL reporting query pack for leadership comparing department headcount, payroll exposure, and active project budgets without modifying source tables.",
                    List.of(
                            "Join `departments`, `employees`, and `projects` cleanly using explicit JOIN predicates.",
                            "Compute aggregated metrics (`COUNT`, `SUM`, `AVG`) grouped by department.",
                            "Apply `WHERE` for row-level filters and `HAVING` for aggregated budget/payroll thresholds.",
                            "Include deterministic `ORDER BY` sorting and readable column aliases."
                    ),
                    List.of(
                            "A documented multi-query SQL script (`SELECT`-only, read-safe).",
                            "Brief explanation of join cardinality (preventing double-counting) and index choices."
                    ),
                    List.of(
                            new ProjectCriterionSpec("Uses explicit JOIN clauses across tables", List.of("(?i)\\bjoin\\b", "(?i)\\bon\\b"), 6),
                            new ProjectCriterionSpec("Computes aggregations with GROUP BY and HAVING/WHERE", List.of("(?i)group\\s+by", "(?i)(sum|avg|count)\\("), 7),
                            new ProjectCriterionSpec("Explains join granularity or indexing trade-offs", List.of("(?i)(index|duplicate|cardinal|order\\s+by|alias)"), 7)
                    ),
                    "Pre-aggregate `employees` and `projects` separately (CTEs or subqueries) before joining to `departments` so project counts don't multiply employee salary sums!",
                    BigDecimal.valueOf(20.00)
            );
        }
        if (containsAny(hay, "oop", "java", "spring")) {
            return new MiniProjectBlueprint(
                    "Polymorphic Notification & Billing Engine",
                    "For a " + role.getTitle() + " backend service, build an extensible notification/billing hierarchy using interfaces, inheritance, encapsulation, and safe null handling.",
                    List.of(
                            "Define a clean interface or abstract base type (e.g., `NotificationChannel` or `PaymentProcessor`).",
                            "Implement at least two concrete subclasses overriding behavior polymorphically.",
                            "Keep internal state private with constructor validation (`Objects.requireNonNull` / guard clauses).",
                            "Write unit test assertions demonstrating polymorphic dispatch."
                    ),
                    List.of(
                            "Interface/base class + 2 concrete implementations in Java.",
                            "Summary of Liskov Substitution and unit test scenarios."
                    ),
                    List.of(
                            new ProjectCriterionSpec("Defines interface or abstract base contract", List.of("(?i)(interface|abstract\\s+class|extends|implements)"), 6),
                            new ProjectCriterionSpec("Implements polymorphic method overriding", List.of("(?i)(@override|public\\s+\\w+\\s+\\w+\\()"), 7),
                            new ProjectCriterionSpec("Includes validation guards and test coverage plan", List.of("(?i)(private|requirenonnull|throw|test|assert)"), 7)
                    ),
                    "Program to the interface in caller code so new channel types can be added without modifying existing dispatch logic.",
                    BigDecimal.valueOf(20.00)
            );
        }
        if (containsAny(hay, "machine learning", "python", "data preprocessing", "data science", "data analysis", "pandas", "statistics")) {
            return new MiniProjectBlueprint(
                    "Leakage-Free Tabular Prediction & Evaluation Pipeline",
                    "As a " + role.getTitle() + ", design an end-to-end Python/ML workflow that cleans raw records, prevents train/test data leakage, trains a baseline classifier, and evaluates generalization.",
                    List.of(
                            "Split dataset (`train_test_split`) BEFORE fitting scalers, imputers, or encoders.",
                            "Handle missing values and outliers reproducibly using a pipeline.",
                            "Compare precision, recall, F1, or ROC-AUC beyond raw accuracy.",
                            "Document baseline comparison and error analysis."
                    ),
                    List.of(
                            "Python pipeline pseudocode or scikit-learn `Pipeline` implementation.",
                            "Evaluation summary explaining metric selection for class imbalance."
                    ),
                    List.of(
                            new ProjectCriterionSpec("Splits data prior to preprocessing to avoid leakage", List.of("(?i)(train_test_split|split|leakage|fit_transform)"), 7),
                            new ProjectCriterionSpec("Handles missing values / preprocessing cleanly", List.of("(?i)(pipeline|imputer|dropna|fillna|scaler|preprocess)"), 6),
                            new ProjectCriterionSpec("Evaluates with F1/precision/recall/ROC-AUC metrics", List.of("(?i)(precision|recall|f1|auc|confusion_matrix|cross_val|metric)"), 7)
                    ),
                    "Remember: call `fit_transform` ONLY on `X_train` and `.transform` on `X_test` (or wrap inside `sklearn.pipeline.Pipeline`).",
                    BigDecimal.valueOf(20.00)
            );
        }
        if (containsAny(hay, "network", "docker", "kubernetes", "cloud", "devops", "security", "linux")) {
            return new MiniProjectBlueprint(
                    "Resilient & Least-Privilege Service Diagnostic Runbook",
                    "As a " + role.getTitle() + ", create a production diagnostic & hardening plan for a microservice experiencing intermittent DNS/port timeouts and overly broad container permissions.",
                    List.of(
                            "Include concrete CLI diagnostic steps (`dig`/`nslookup`, `ss`/`netstat`, `curl -v`, container logs).",
                            "Remediate container/service privileges (`USER` non-root, read-only root FS, secret env injection).",
                            "Add readiness/liveness health probes and explicit network/firewall allow rules."
                    ),
                    List.of(
                            "Step-by-step troubleshooting command sequence + hardened config snippet.",
                            "Short postmortem verification checklist."
                    ),
                    List.of(
                            new ProjectCriterionSpec("Covers DNS/port/HTTP diagnostic commands", List.of("(?i)(dig|nslookup|curl|ss\\s|netstat|ping|traceroute|logs)"), 7),
                            new ProjectCriterionSpec("Enforces least-privilege / non-root runtime controls", List.of("(?i)(user\\s|runasnonroot|least|readonly|firewall|policy)"), 7),
                            new ProjectCriterionSpec("Defines health probe and rollback/verification plan", List.of("(?i)(healthcheck|readiness|liveness|probe|verify|alert)"), 6)
                    ),
                    "Walk through OSI/network layers bottom-up (DNS -> TCP socket -> TLS -> HTTP status) and verify container health endpoints.",
                    BigDecimal.valueOf(20.00)
            );
        }

        return new MiniProjectBlueprint(
                skill.getName() + " Applied Production Mini-Project",
                "For your " + role.getTitle() + " goal (" + difficulty.getDisplayLabel() + " level), build and verify a clean module demonstrating " + skill.getName() + " with defensive validation, automated checks, and clear documentation.",
                List.of(
                        "Define crisp input/output contracts with explicit error handling for invalid inputs.",
                        "Implement the core " + skill.getName() + " workflow cleanly without hardcoded secrets.",
                        "Verify normal, boundary, and failure paths with repeatable test cases."
                ),
                List.of(
                        "Working implementation snippet or architecture specification.",
                        "Verification summary listing 3 tested edge cases and outcomes."
                ),
                List.of(
                        new ProjectCriterionSpec("Defines input validation & error handling", List.of("(?i)(validat|error|exception|null|guard|edge)"), 7),
                        new ProjectCriterionSpec("Demonstrates core skill implementation details", List.of("(?i)(implement|design|interface|function|service|query|pipeline|test)"), 7),
                        new ProjectCriterionSpec("Provides verification and edge-case test evidence", List.of("(?i)(test|verify|assert|case|metric|output)"), 6)
                ),
                "Break the deliverable into: (1) interface contract, (2) safe implementation, and (3) concrete failure-mode verification.",
                BigDecimal.valueOf(20.00)
        );
    }

    private List<ExerciseBlueprint> buildSqlExercises(Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "expectedQuery", "SELECT d.name AS department_name, COUNT(e.id) AS employee_count FROM departments d LEFT JOIN employees e ON d.id = e.department_id GROUP BY d.id, d.name ORDER BY employee_count DESC, d.name ASC",
                "ordered", true
        ));
        String eval2 = json(Map.of(
                "options", List.of(
                        Map.of("key", "A", "text", "WHERE filters rows before GROUP BY; HAVING filters grouped/aggregated rows after GROUP BY"),
                        Map.of("key", "B", "text", "HAVING executes before JOINs and can replace WHERE for all column checks"),
                        Map.of("key", "C", "text", "LEFT JOIN drops rows from the left table if no match exists on the right"),
                        Map.of("key", "D", "text", "COUNT(*) ignores all columns including non-null primary keys")
                ),
                "correctOption", "A"
        ));
        return List.of(
                new ExerciseBlueprint(
                        "SQL Exercise: Write JOIN & Aggregation Query",
                        "Query the SQL sandbox tables (`departments` and `employees`) to list each department's `name` as `department_name` and its headcount as `employee_count` (including departments with 0 employees), ordered by `employee_count` descending then `d.name` ascending.",
                        "Write a single read-only SELECT query using LEFT JOIN, GROUP BY, and ORDER BY.",
                        "Use LEFT JOIN so departments without employees appear with count 0 (`COUNT(e.id)`).",
                        QuestionType.SQL_TASK,
                        difficulty,
                        "SELECT d.name AS department_name, COUNT(e.id) AS employee_count\nFROM departments d\nLEFT JOIN employees e ON ...\nGROUP BY ...\nORDER BY ...;",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "LEFT JOIN keeps all rows from `departments`, and COUNT(e.id) counts non-null joined employees accurately."
                ),
                new ExerciseBlueprint(
                        "SQL Concept Check: Filtering & Join Semantics",
                        "When writing aggregate SQL reports for " + skill.getName() + ", which statement is accurate?",
                        "Choose the single best option (A, B, C, or D).",
                        "Think about SQL logical query execution order: FROM/JOIN -> WHERE -> GROUP BY -> HAVING -> SELECT -> ORDER BY.",
                        QuestionType.CONCEPT_CHECK,
                        difficulty,
                        "",
                        eval2,
                        BigDecimal.valueOf(10.00),
                        "WHERE filters ungrouped rows early; HAVING filters groups produced by GROUP BY."
                )
        );
    }

    private List<ExerciseBlueprint> buildOopExercises(Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "rubric", List.of(
                        Map.of("description", "Declare base Shape interface or abstract class with area() method", "requiredPatterns", List.of("(?i)(interface|abstract\\s+class)\\s+Shape", "area\\s*\\("), "points", 4),
                        Map.of("description", "Implement Circle subclass overriding area()", "requiredPatterns", List.of("class\\s+Circle\\s+(implements|extends)\\s+Shape", "@Override"), "points", 3),
                        Map.of("description", "Implement Rectangle subclass overriding area() cleanly", "requiredPatterns", List.of("class\\s+Rectangle\\s+(implements|extends)\\s+Shape"), "points", 3)
                )
        ));
        return List.of(
                new ExerciseBlueprint(
                        "Java OOP Exercise: Implement Inheritance & Polymorphism",
                        "Implement a `Shape` interface (or abstract class) with `double area()`, and two subclasses `Circle` and `Rectangle` that override `area()` polymorphically using `@Override`.",
                        "Complete the polymorphic Java class hierarchy below.",
                        "Declare `interface Shape { double area(); }`, then `class Circle implements Shape` and `class Rectangle implements Shape` with `@Override`.",
                        QuestionType.CODING_TASK,
                        difficulty,
                        "interface Shape {\n    double area();\n}\n\nclass Circle implements Shape {\n    private final double radius;\n    Circle(double radius) { this.radius = radius; }\n    // TODO: override area()\n}\n\n// TODO: implement Rectangle\n",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "Programming against a shared `Shape` abstraction allows callers to invoke `shape.area()` polymorphically without type-switching."
                )
        );
    }

    private List<ExerciseBlueprint> buildJavaExercises(Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "rubric", List.of(
                        Map.of("description", "Validate null or empty list safely", "requiredPatterns", List.of("(?i)(==\\s*null|isEmpty\\(|Objects\\.requireNonNull)"), "points", 4),
                        Map.of("description", "Use equals() rather than == for String/object comparison", "requiredPatterns", List.of("\\.equals(IgnoreCase)?\\("), "points", 3),
                        Map.of("description", "Iterate and accumulate matching count or transformed result", "requiredPatterns", List.of("(?i)(for\\s*\\(|stream\\()"), "points", 3)
                )
        ));
        return List.of(
                new ExerciseBlueprint(
                        "Java Practice: Null-Safe Collection Filtering",
                        "Implement `countActiveNames(List<String> names, String target)` in Java: guard against `null`/empty inputs, iterate over `names`, compare strings safely using `.equals(...)` (not `==`), and return the match count.",
                        "Write safe Java collection handling code avoiding NullPointerException and reference equality bugs.",
                        "Guard `names == null || target == null`, then loop and check `target.equals(item)`.",
                        QuestionType.CODING_TASK,
                        difficulty,
                        "public int countActiveNames(List<String> names, String target) {\n    // TODO: guard nulls, loop over names, use .equals safely\n    return 0;\n}\n",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "Null guards plus `.equals()` prevent NullPointerException and String Pool identity comparison bugs."
                )
        );
    }

    private List<ExerciseBlueprint> buildPythonExercises(Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "rubric", List.of(
                        Map.of("description", "Handle empty input or missing keys/None values safely", "requiredPatterns", List.of("(?i)(if\\s+not|is\\s+None|dropna|fillna|get\\()"), "points", 4),
                        Map.of("description", "Transform or aggregate numeric records via comprehension/loop/pandas", "requiredPatterns", List.of("(?i)(for\\s+|groupby|mean\\(|sum\\(|append\\()"), "points", 3),
                        Map.of("description", "Return normalized/cleaned structured output", "requiredPatterns", List.of("return\\s+"), "points", 3)
                )
        ));
        return List.of(
                new ExerciseBlueprint(
                        "Python Exercise: Data Cleaning & Aggregation",
                        "Solve this data manipulation task in Python: write `normalize_scores(records)` taking a list of dicts (`{'name': str, 'score': float|None}`) to skip `None` / negative scores, handle empty lists safely, and compute `{name: normalized_score}` or mean summary.",
                        "Write clean Python handling None values and empty collections safely.",
                        "Check `if not records`, skip `r.get('score') is None`, then aggregate or normalize cleanly.",
                        QuestionType.CODING_TASK,
                        difficulty,
                        "def normalize_scores(records):\n    # TODO: filter invalid/None scores, guard empty list, return cleaned dict/average\n    pass\n",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "Explicitly guarding `None` and empty inputs keeps data pipelines resilient against messy real-world records."
                )
        );
    }

    private List<ExerciseBlueprint> buildMachineLearningExercises(Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "rubric", List.of(
                        Map.of("description", "Split train and test data before fitting transforms", "requiredPatterns", List.of("(?i)(train_test_split|split)"), "points", 4),
                        Map.of("description", "Fit scaler/pipeline and model on training data cleanly", "requiredPatterns", List.of("(?i)(\\.fit\\(|Pipeline|StandardScaler|LogisticRegression|RandomForest)"), "points", 3),
                        Map.of("description", "Evaluate test predictions with generalization metric", "requiredPatterns", List.of("(?i)(predict\\(|f1_score|accuracy_score|roc_auc|classification_report|score\\()"), "points", 3)
                )
        ));
        return List.of(
                new ExerciseBlueprint(
                        "ML Exercise: Train & Evaluate a Leakage-Free Model",
                        "Implement a Python/scikit-learn snippet that splits `X, y` with `train_test_split`, wraps preprocessing (`StandardScaler`) + a classifier in `Pipeline` (or calls `fit` only on train), predicts on `X_test`, and evaluates with `f1_score` or `classification_report`.",
                        "Prevent train-test leakage while fitting and evaluating a classifier.",
                        "Call `train_test_split(X, y, test_size=0.2, random_state=42)` first, fit on `(X_train, y_train)`, and score `(y_test, preds)`.",
                        QuestionType.CODING_TASK,
                        difficulty,
                        "from sklearn.model_selection import train_test_split\nfrom sklearn.pipeline import Pipeline\nfrom sklearn.preprocessing import StandardScaler\nfrom sklearn.linear_model import LogisticRegression\nfrom sklearn.metrics import f1_score\n\ndef train_and_evaluate(X, y):\n    # TODO: split, fit pipeline on train, predict & evaluate on test\n    pass\n",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "Splitting before scaling ensures test statistics never leak into training normalization."
                )
        );
    }

    private List<ExerciseBlueprint> buildNetworkingAndInfraExercises(JobRole role, Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "minWords", 15,
                "rubric", List.of(
                        Map.of("description", "Check DNS resolution (dig / nslookup / /etc/resolv.conf)", "requiredPatterns", List.of("(?i)(dig|nslookup|dns|resolve)"), "points", 3),
                        Map.of("description", "Verify TCP port/socket reachability & firewall rules (ss/nc/curl/security group)", "requiredPatterns", List.of("(?i)(ss\\s|netstat|nc\\s|telnet|curl|port|firewall|security group)"), "points", 4),
                        Map.of("description", "Inspect service logs / TLS handshake / container health", "requiredPatterns", List.of("(?i)(log|tls|ssl|cert|timeout|health|listen|0\\.0\\.0\\.0)"), "points", 3)
                ),
                "forbiddenPatterns", List.of("(?i)(disable firewall|chmod\\s+777)")
        ));
        return List.of(
                new ExerciseBlueprint(
                        "Networking & Ops Exercise: Diagnose Service Connectivity Failure",
                        "Scenario (" + role.getTitle() + " · " + skill.getName() + "): An API container fails to reach an internal service (`Connection timed out` or `Could not resolve host`). Detail your step-by-step diagnostic sequence covering DNS, listening sockets/ports, firewall/security groups, and TLS/service logs.",
                        "Provide specific CLI tools and what each check confirms.",
                        "Walk up the stack: DNS (`dig`), socket/port listening (`ss -tulpn` / `nc -zv`), HTTP/TLS (`curl -v`), and container logs.",
                        QuestionType.SCENARIO_TASK,
                        difficulty,
                        "",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "Layer-by-layer isolation quickly separates DNS failures, closed/firewalled ports, loopback-only bindings, and TLS/app crashes."
                )
        );
    }

    private List<ExerciseBlueprint> buildGeneralEngineeringExercises(JobRole role, Skill skill, Difficulty difficulty) {
        String eval1 = json(Map.of(
                "minWords", 12,
                "rubric", List.of(
                        Map.of("description", "Identify root causes or boundary checks", "requiredPatterns", List.of("(?i)(validat|edge|log|metric|test|contract|error)"), "points", 5),
                        Map.of("description", "Propose concrete verification and safe implementation", "requiredPatterns", List.of("(?i)(assert|automate|ci|review|timeout|rollback|design)"), "points", 5)
                ),
                "forbiddenPatterns", List.of("(?i)(skip tests|ignore errors)")
        ));
        return List.of(
                new ExerciseBlueprint(
                        skill.getName() + " Applied Practice Scenario",
                        "For a " + role.getTitle() + " workflow using " + skill.getName() + ", explain how you validate inputs at boundaries, handle failures observably, and write automated checks to prevent regressions.",
                        "Write a concise, concrete engineering answer (at least 12 words).",
                        "Include explicit validation, observability/logging, and automated regression test checks.",
                        QuestionType.SCENARIO_TASK,
                        difficulty,
                        "",
                        eval1,
                        BigDecimal.valueOf(10.00),
                        "Clear boundary contracts, observable errors, and automated tests make changes reliable."
                )
        );
    }

    private String buildWrittenExplanation(JobRole role, Skill skill, String hay, ProficiencyStatus status) {
        String contextLine = switch (status) {
            case NEEDS_IMPROVEMENT -> "You scored below the mastery threshold in this area—prioritize mastering core mechanics and fixing recurring boundary/error bugs before timed retakes.";
            case UNTESTED -> "This skill was not yet assessed in your attempt—this guide establishes a solid practical baseline before your next assessment.";
            case DEMONSTRATED -> "You already demonstrated baseline proficiency—focus here on architectural trade-offs, performance, and production hardening.";
        };

        if (containsAny(hay, "sql", "postgres", "mysql", "database")) {
            return contextLine + "\n\n"
                    + "Key SQL Principles for " + role.getTitle() + ":\n"
                    + "1. Execution Order: FROM / JOIN -> WHERE -> GROUP BY -> HAVING -> SELECT -> ORDER BY -> LIMIT.\n"
                    + "2. JOIN Cardinality: Always verify whether a JOIN is 1:1 or 1:N before aggregating (`SUM`/`COUNT`); pre-aggregate child tables in a CTE when joining multiple child tables.\n"
                    + "3. Read-Only Safety & Indexing: Filter high-cardinality predicates in `WHERE` (not `HAVING`) so B-tree indexes can be leveraged efficiently.";
        }
        if (containsAny(hay, "java", "oop", "spring")) {
            return contextLine + "\n\n"
                    + "Key Java & OOP Mechanics for " + role.getTitle() + ":\n"
                    + "1. Value vs Reference Equality: Use `.equals()` / `Objects.equals()` for objects and Strings (`==` checks object identity, affected by String Pool & Integer Cache -128..127).\n"
                    + "2. Polymorphism & Contracts: Code against interfaces (`List`, `Shape`, service ports) and annotate overrides with `@Override` so compiler checks method signatures.\n"
                    + "3. Defensive Boundaries: Fail fast on null/illegal arguments rather than silently swallowing exceptions.";
        }
        if (containsAny(hay, "python", "machine learning", "data preprocessing", "data science", "data analysis", "pandas", "statistics")) {
            return contextLine + "\n\n"
                    + "Key Python & ML Principles for " + role.getTitle() + ":\n"
                    + "1. Reproducible Pipelines: Split train/validation/test sets BEFORE fitting scalers, encoders, or imputers to prevent target/data leakage.\n"
                    + "2. Metric Alignment: Accuracy misleads on imbalanced datasets—inspect precision, recall, F1, and confusion matrices.\n"
                    + "3. Guard Data Shapes: Handle missing (`None`/`NaN`), empty collections, and schema drift upfront.";
        }
        return contextLine + "\n\n"
                + "Core Engineering Practice for " + skill.getName() + " (" + role.getTitle() + "):\n"
                + "1. Define explicit input/output contracts and handle missing/malformed state cleanly.\n"
                + "2. Isolate responsibilities into testable units with predictable failure modes.\n"
                + "3. Verify behavior under normal, boundary, and load/error conditions using reproducible checks.";
    }

    private String buildConceptSummary(JobRole role, Skill skill, String hay) {
        if (containsAny(hay, "sql", "postgres", "mysql")) {
            return "• INNER JOIN = matching rows only; LEFT JOIN = all left rows + NULL where unmatched.\n• WHERE filters rows pre-grouping; HAVING filters groups post-grouping.\n• Never mix non-aggregated columns in SELECT without listing them in GROUP BY.";
        }
        if (containsAny(hay, "java", "oop")) {
            return "• Encapsulation protects invariants via private fields + validated methods.\n• Polymorphism resolves overridden instance methods dynamically at runtime.\n• Prefer composition + small interfaces over deep rigid class hierarchies.";
        }
        if (containsAny(hay, "python", "machine learning", "data preprocessing", "data science", "data analysis", "pandas")) {
            return "• `train_test_split` BEFORE `fit_transform` -> zero test-set leakage.\n• Wrap preprocessing + estimator in `sklearn.pipeline.Pipeline`.\n• Validate empty/None edge cases before aggregations.";
        }
        return "• Role Relevance: Core competency for " + role.getTitle() + ".\n• Golden Rule: Validate early, keep components decoupled, and test failure paths explicitly.";
    }

    private String buildCodeExample(Skill skill, String hay) {
        if (containsAny(hay, "sql", "postgres", "mysql")) {
            return """
                    -- Safe department payroll summary using LEFT JOIN + HAVING
                    SELECT d.name AS department_name,
                           COUNT(e.id) AS headcount,
                           COALESCE(ROUND(AVG(e.salary), 2), 0) AS avg_salary
                    FROM departments d
                    LEFT JOIN employees e ON e.department_id = d.id
                    GROUP BY d.id, d.name
                    HAVING COUNT(e.id) >= 1
                    ORDER BY avg_salary DESC;
                    """;
        }
        if (containsAny(hay, "java", "oop", "spring")) {
            return """
                    // Polymorphic contract + safe input validation
                    public interface DiscountPolicy {
                        double apply(double amount);
                    }

                    public final class PercentageDiscount implements DiscountPolicy {
                        private final double rate;
                        public PercentageDiscount(double rate) {
                            if (rate < 0 || rate > 1) throw new IllegalArgumentException("Invalid rate");
                            this.rate = rate;
                        }
                        @Override
                        public double apply(double amount) {
                            return Math.max(0.0, amount * (1.0 - rate));
                        }
                    }
                    """;
        }
        if (containsAny(hay, "python", "machine learning", "data preprocessing", "data science", "data analysis", "pandas")) {
            return """
                    # Leakage-free scikit-learn pipeline example
                    from sklearn.model_selection import train_test_split
                    from sklearn.pipeline import Pipeline
                    from sklearn.preprocessing import StandardScaler
                    from sklearn.linear_model import LogisticRegression

                    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=0.2, random_state=42)
                    pipe = Pipeline([("scaler", StandardScaler()), ("clf", LogisticRegression())])
                    pipe.fit(X_train, y_train)
                    score = pipe.score(X_test, y_test)
                    """;
        }
        return """
                # Layer-by-layer service connectivity & config check
                dig +short internal-api.local
                ss -tulpn | grep 8080
                curl -i --max-time 3 http://internal-api.local:8080/actuator/health
                """;
    }

    private List<ExternalLinkSpec> pickTrustedExternalLinks(String hay) {
        if (containsAny(hay, "sql", "postgres", "mysql", "database")) {
            return List.of(
                    new ExternalLinkSpec("PostgreSQL Official Tutorial — Joins & Aggregates", ResourceType.DOCUMENTATION,
                            "PostgreSQL Docs", "https://www.postgresql.org/docs/current/tutorial-join.html",
                            "Official reference for INNER/OUTER JOINs and query behavior.", 25),
                    new ExternalLinkSpec("GeeksforGeeks SQL Tutorial & Practice Guide", ResourceType.ARTICLE,
                            "GeeksforGeeks", "https://www.geeksforgeeks.org/sql-tutorial/",
                            "Structured SQL reference covering SELECT, JOIN, GROUP BY, and subqueries.", 20)
            );
        }
        if (containsAny(hay, "java", "oop", "spring")) {
            return List.of(
                    new ExternalLinkSpec("Dev.java Official Java Learning Path", ResourceType.DOCUMENTATION,
                            "Oracle Dev.java", "https://dev.java/learn/",
                            "Official Java tutorials covering classes, OOP, inheritance, collections, and exceptions.", 30),
                    new ExternalLinkSpec("GeeksforGeeks Java OOP & Core Guide", ResourceType.ARTICLE,
                            "GeeksforGeeks", "https://www.geeksforgeeks.org/java/",
                            "Practical Java examples for inheritance, polymorphism, and collections.", 20)
            );
        }
        if (containsAny(hay, "machine learning", "scikit", "deep learning", "model")) {
            return List.of(
                    new ExternalLinkSpec("scikit-learn Getting Started — Pipelines & Evaluation", ResourceType.DOCUMENTATION,
                            "scikit-learn", "https://scikit-learn.org/stable/getting_started.html",
                            "Official scikit-learn guide to pipelines, cross-validation, and model evaluation.", 30),
                    new ExternalLinkSpec("freeCodeCamp Machine Learning Curriculum", ResourceType.VIDEO,
                            "freeCodeCamp", "https://www.freecodecamp.org/learn/",
                            "Trusted interactive curriculum and guided video lessons for ML fundamentals.", 45)
            );
        }
        if (containsAny(hay, "python", "pandas")) {
            return List.of(
                    new ExternalLinkSpec("Python Official Tutorial", ResourceType.DOCUMENTATION,
                            "Python.org", "https://docs.python.org/3/tutorial/",
                            "Official Python 3 documentation covering data structures, functions, and modules.", 30),
                    new ExternalLinkSpec("freeCodeCamp Scientific Computing with Python", ResourceType.VIDEO,
                            "freeCodeCamp", "https://www.freecodecamp.org/learn/",
                            "Trusted interactive Python exercises and guided curriculum.", 40)
            );
        }
        if (containsAny(hay, "react", "javascript", "typescript", "frontend")) {
            return List.of(
                    new ExternalLinkSpec("MDN Web Docs — JavaScript & Web APIs", ResourceType.DOCUMENTATION,
                            "MDN", "https://developer.mozilla.org/en-US/docs/Web/JavaScript",
                            "Authoritative MDN reference for modern JavaScript and browser APIs.", 30),
                    new ExternalLinkSpec("React Official Documentation", ResourceType.DOCUMENTATION,
                            "React.dev", "https://react.dev/learn",
                            "Official interactive React mental model, state, and effects guide.", 25)
            );
        }
        if (containsAny(hay, "docker", "kubernetes", "cloud", "devops", "security", "network")) {
            return List.of(
                    new ExternalLinkSpec("Docker Official Getting Started Guide", ResourceType.DOCUMENTATION,
                            "Docker Docs", "https://docs.docker.com/get-started/",
                            "Official container workflow, Dockerfile, and least-privilege guide.", 25),
                    new ExternalLinkSpec("OWASP Cheat Sheet Series", ResourceType.DOCUMENTATION,
                            "OWASP", "https://cheatsheetseries.owasp.org/",
                            "Industry-standard application & infrastructure security checklists.", 20)
            );
        }
        return List.of(
                new ExternalLinkSpec("MDN Web Docs & Engineering Reference", ResourceType.DOCUMENTATION,
                        "MDN", "https://developer.mozilla.org/",
                        "Trusted engineering documentation and architectural reference.", 25),
                new ExternalLinkSpec("freeCodeCamp Curriculum Hub", ResourceType.VIDEO,
                        "freeCodeCamp", "https://www.freecodecamp.org/learn/",
                        "Structured interactive tutorials and video lessons.", 35)
        );
    }

    private String domainKey(Skill skill) {
        return (safe(skill.getCode()) + " " + safe(skill.getName()) + " " + safe(skill.getDescription())).toLowerCase(Locale.ROOT);
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private String json(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize exercise config JSON.", ex);
        }
    }

    private record ExternalLinkSpec(
            String title,
            ResourceType type,
            String provider,
            String url,
            String description,
            int minutes
    ) {}
}
