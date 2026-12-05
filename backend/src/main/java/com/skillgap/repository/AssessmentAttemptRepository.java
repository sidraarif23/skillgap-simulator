package com.skillgap.repository;

import com.skillgap.model.AssessmentAttempt;
import com.skillgap.model.enums.AttemptStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Long> {
    int countByUserIdAndRoleId(Long userId, Long roleId);
    Optional<AssessmentAttempt> findByIdAndUserId(Long id, Long userId);
    List<AssessmentAttempt> findByUserIdAndStatusOrderByAttemptNumberAsc(Long userId, AttemptStatus status);
    List<AssessmentAttempt> findByUserIdAndRoleIdAndStatusOrderByAttemptNumberAsc(Long userId, Long roleId, AttemptStatus status);
}
