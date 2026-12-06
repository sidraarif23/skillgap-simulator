package com.skillgap.model;

import com.skillgap.model.enums.Difficulty;
import com.skillgap.model.enums.QuestionType;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Interactive, graded practice exercise embedded directly inside a RoadmapModule.
 */
@Entity
@Table(name = "module_exercises")
public class ModuleExercise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private RoadmapModule module;

    @Column(name = "exercise_order", nullable = false)
    private int exerciseOrder = 1;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(columnDefinition = "TEXT")
    private String instructions;

    @Column(columnDefinition = "TEXT")
    private String hints;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 30)
    private QuestionType questionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty = Difficulty.INTERMEDIATE;

    @Column(name = "starter_code", columnDefinition = "TEXT")
    private String starterCode;

    @Column(name = "evaluation_config_json", nullable = false, columnDefinition = "TEXT")
    private String evaluationConfigJson;

    @Column(name = "max_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxScore = BigDecimal.valueOf(10.00);

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_question_id")
    private Question linkedQuestion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public RoadmapModule getModule() { return module; }
    public void setModule(RoadmapModule module) { this.module = module; }

    public int getExerciseOrder() { return exerciseOrder; }
    public void setExerciseOrder(int exerciseOrder) { this.exerciseOrder = exerciseOrder; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    public String getHints() { return hints; }
    public void setHints(String hints) { this.hints = hints; }

    public QuestionType getQuestionType() { return questionType; }
    public void setQuestionType(QuestionType questionType) { this.questionType = questionType; }

    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; }

    public String getStarterCode() { return starterCode; }
    public void setStarterCode(String starterCode) { this.starterCode = starterCode; }

    public String getEvaluationConfigJson() { return evaluationConfigJson; }
    public void setEvaluationConfigJson(String evaluationConfigJson) { this.evaluationConfigJson = evaluationConfigJson; }

    public BigDecimal getMaxScore() { return maxScore; }
    public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public Question getLinkedQuestion() { return linkedQuestion; }
    public void setLinkedQuestion(Question linkedQuestion) { this.linkedQuestion = linkedQuestion; }
}
