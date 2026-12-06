package com.skillgap.repository;

import com.skillgap.model.AssessmentAttempt;
import com.skillgap.model.enums.AttemptStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Long> {
    int countByUserIdAndRoleId(Long userId, Long roleId);
    int countByRoleId(Long roleId);
    Optional<AssessmentAttempt> findByIdAndUserId(Long id, Long userId);
    List<AssessmentAttempt> findByUserIdAndStatusOrderByAttemptNumberAsc(Long userId, AttemptStatus status);
    List<AssessmentAttempt> findByUserIdAndRoleIdAndStatusOrderByAttemptNumberAsc(Long userId, Long roleId, AttemptStatus status);
    Optional<AssessmentAttempt> findTopByUserIdAndRoleIdAndStatusOrderByAttemptNumberDesc(Long userId, Long roleId, AttemptStatus status);

    @Query("SELECT a FROM AssessmentAttempt a JOIN FETCH a.role WHERE a.user.id = :userId ORDER BY a.attemptNumber ASC")
    List<AssessmentAttempt> findAllWithRoleByUserId(@Param("userId") Long userId);

    @Query("SELECT a FROM AssessmentAttempt a JOIN FETCH a.role WHERE a.user.id = :userId AND a.status = :status ORDER BY a.attemptNumber ASC")
    List<AssessmentAttempt> findByUserIdAndStatusWithRoleOrderByAttemptNumberAsc(@Param("userId") Long userId, @Param("status") AttemptStatus status);
}
