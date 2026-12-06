package com.skillgap.model;

import com.skillgap.model.enums.SkillCategory;
import com.skillgap.model.enums.SkillSourceType;
import jakarta.persistence.*;

/**
 * Core technical, foundational, or supporting skill tested by practical assessment tasks.
 */
@Entity
@Table(name = "skills")
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SkillCategory category = SkillCategory.TECHNICAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private SkillSourceType sourceType = SkillSourceType.SEEDED;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public SkillCategory getCategory() { return category; }
    public void setCategory(SkillCategory category) { this.category = category; }

    public SkillSourceType getSourceType() { return sourceType; }
    public void setSourceType(SkillSourceType sourceType) { this.sourceType = sourceType; }
}
