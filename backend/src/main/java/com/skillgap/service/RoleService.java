package com.skillgap.service;

import com.skillgap.dto.RoleDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.JobRole;
import com.skillgap.model.RoleSkill;
import com.skillgap.repository.JobRoleRepository;
import com.skillgap.repository.QuestionRepository;
import com.skillgap.repository.RoleSkillRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Provides target job roles and their predefined skill mappings.
 */
@Service
public class RoleService {

    private final JobRoleRepository jobRoleRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final QuestionRepository questionRepository;

    public RoleService(JobRoleRepository jobRoleRepository,
                       RoleSkillRepository roleSkillRepository,
                       QuestionRepository questionRepository) {
        this.jobRoleRepository = jobRoleRepository;
        this.roleSkillRepository = roleSkillRepository;
        this.questionRepository = questionRepository;
    }

    public List<RoleDtos.JobRoleDto> listRoles() {
        return jobRoleRepository.findAllByOrderByIdAsc().stream()
                .map(r -> new RoleDtos.JobRoleDto(r.getId(), r.getCode(), r.getTitle(), r.getDescription(), r.isActive()))
                .toList();
    }

    public RoleDtos.RoleSkillMapDto getRoleSkillMap(Long roleId) {
        JobRole role = jobRoleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job role not found."));

        List<RoleSkill> mappings = roleSkillRepository.findByRoleIdOrderByIdAsc(roleId);
        List<RoleDtos.RoleSkillDto> skillDtos = mappings.stream().map(rs -> {
            Long skillId = rs.getSkill().getId();
            int assessmentCount = questionRepository.findBySkillIdAndPracticeOnlyFalse(skillId).size();
            int practiceCount = questionRepository.findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(skillId).size();
            return new RoleDtos.RoleSkillDto(
                    skillId,
                    rs.getSkill().getCode(),
                    rs.getSkill().getName(),
                    rs.getSkill().getDescription(),
                    rs.getWeightPercent(),
                    rs.getDemonstratedThreshold(),
                    rs.getMinQuestions(),
                    assessmentCount,
                    practiceCount
            );
        }).toList();

        RoleDtos.JobRoleDto roleDto = new RoleDtos.JobRoleDto(
                role.getId(), role.getCode(), role.getTitle(), role.getDescription(), role.isActive()
        );
        return new RoleDtos.RoleSkillMapDto(roleDto, skillDtos);
    }
}
