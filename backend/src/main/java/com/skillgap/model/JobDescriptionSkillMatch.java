package com.skillgap.model;

import com.skillgap.model.enums.JdRequirementType;
import com.skillgap.model.enums.SkillMatchStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Per-requirement skill evidence match stored for a JobDescriptionAnalysis.
 */
@Entity
@Table(name = "job_description_skill_matches")
public class JobDescriptionSkillMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id", nullable = false)
    private JobDescriptionAnalysis analysis;

    @Column(name = "skill_name", nullable = false, length = 150)
    private String skillName;

    @Enumerated(EnumType.STRING)
    @Column(name = "requirement_type", nullable = false, length = 20)
    private JdRequirementType requirementType = JdRequirementType.REQUIRED;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "matched_skill_id")
    private Skill matchedSkill;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 30)
    private SkillMatchStatus matchStatus = SkillMatchStatus.NOT_YET_EVALUATED;

    @Column(name = "assessment_score_percent", precision = 5, scale = 2)
    private BigDecimal assessmentScorePercent;

    @Column(name = "requirement_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal requirementWeight = BigDecimal.valueOf(2.00);

    @Column(name = "evidence_note", nullable = false, columnDefinition = "TEXT")
    private String evidenceNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public JobDescriptionAnalysis getAnalysis() { return analysis; }
    public void setAnalysis(JobDescriptionAnalysis analysis) { this.analysis = analysis; }

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public JdRequirementType getRequirementType() { return requirementType; }
    public void setRequirementType(JdRequirementType requirementType) { this.requirementType = requirementType; }

    public Skill getMatchedSkill() { return matchedSkill; }
    public void setMatchedSkill(Skill matchedSkill) { this.matchedSkill = matchedSkill; }

    public SkillMatchStatus getMatchStatus() { return matchStatus; }
    public void setMatchStatus(SkillMatchStatus matchStatus) { this.matchStatus = matchStatus; }

    public BigDecimal getAssessmentScorePercent() { return assessmentScorePercent; }
    public void setAssessmentScorePercent(BigDecimal assessmentScorePercent) { this.assessmentScorePercent = assessmentScorePercent; }

    public BigDecimal getRequirementWeight() { return requirementWeight; }
    public void setRequirementWeight(BigDecimal requirementWeight) { this.requirementWeight = requirementWeight; }

    public String getEvidenceNote() { return evidenceNote; }
    public void setEvidenceNote(String evidenceNote) { this.evidenceNote = evidenceNote; }
}
