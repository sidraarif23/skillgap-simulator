package com.skillgap.dto;

import java.math.BigDecimal;
import java.util.List;

public final class RoleDtos {

    private RoleDtos() {}

    public record JobRoleDto(
            Long id,
            String code,
            String title,
            String description,
            boolean active
    ) {}

    public record RoleSkillDto(
            Long skillId,
            String skillCode,
            String skillName,
            String skillDescription,
            BigDecimal weightPercent,
            BigDecimal demonstratedThreshold,
            int minQuestions,
            int assessmentQuestionCount,
            int practiceQuestionCount
    ) {}

    public record RoleSkillMapDto(
            JobRoleDto role,
            List<RoleSkillDto> skills
    ) {}
}
