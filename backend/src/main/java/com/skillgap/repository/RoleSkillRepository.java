package com.skillgap.repository;

import com.skillgap.model.RoleSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;

public interface RoleSkillRepository extends JpaRepository<RoleSkill, Long> {
    List<RoleSkill> findByRoleIdOrderByIdAsc(Long roleId);

    @Query("SELECT rs FROM RoleSkill rs JOIN FETCH rs.skill WHERE rs.role.id IN :roleIds ORDER BY rs.role.id ASC, rs.id ASC")
    List<RoleSkill> findByRoleIdInWithSkillOrderByIdAsc(@Param("roleIds") Collection<Long> roleIds);
}
