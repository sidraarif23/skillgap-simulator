package com.skillgap.repository;

import com.skillgap.model.JobRole;
import com.skillgap.model.enums.RoleVisibility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobRoleRepository extends JpaRepository<JobRole, Long> {
    List<JobRole> findAllByOrderByIdAsc();
    List<JobRole> findByActiveTrueAndVisibilityOrderByIdAsc(RoleVisibility visibility);
    List<JobRole> findByActiveTrueAndVisibilityAndPopularTrueOrderByIdAsc(RoleVisibility visibility);
    List<JobRole> findByCreatedByUserIdAndActiveTrueOrderByIdDesc(Long userId);
    Optional<JobRole> findByVisibilityAndNormalizedTitle(RoleVisibility visibility, String normalizedTitle);
    Optional<JobRole> findByCreatedByUserIdAndNormalizedTitle(Long userId, String normalizedTitle);
    boolean existsByCode(String code);
}
