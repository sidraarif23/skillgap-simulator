package com.skillgap.repository;

import com.skillgap.model.MiniProjectSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MiniProjectSubmissionRepository extends JpaRepository<MiniProjectSubmission, Long> {
    List<MiniProjectSubmission> findByUserIdAndMiniProjectIdIn(Long userId, List<Long> miniProjectIds);
    Optional<MiniProjectSubmission> findByMiniProjectIdAndUserId(Long miniProjectId, Long userId);
    List<MiniProjectSubmission> findByUserIdAndPassedTrueOrderBySubmittedAtDescIdDesc(Long userId);

    @Query("SELECT mps FROM MiniProjectSubmission mps JOIN FETCH mps.miniProject mp JOIN FETCH mp.module m JOIN FETCH m.skill JOIN FETCH m.roadmap r JOIN FETCH r.role WHERE mps.user.id = :userId AND mps.passed = true ORDER BY mps.submittedAt DESC, mps.id DESC")
    List<MiniProjectSubmission> findPassedWithDetailsByUserId(@Param("userId") Long userId);
}
