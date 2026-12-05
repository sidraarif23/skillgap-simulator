package com.skillgap.repository;

import com.skillgap.model.RoleSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoleSkillRepository extends JpaRepository<RoleSkill, Long> {
    List<RoleSkill> findByRoleIdOrderByIdAsc(Long roleId);
}
