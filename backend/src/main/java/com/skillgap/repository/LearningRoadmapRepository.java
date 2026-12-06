package com.skillgap.repository;

import com.skillgap.model.LearningRoadmap;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LearningRoadmapRepository extends JpaRepository<LearningRoadmap, Long> {
    Optional<LearningRoadmap> findByIdAndUserId(Long id, Long userId);
    Optional<LearningRoadmap> findTopByUserIdAndCurrentTrueOrderByCreatedAtDescIdDesc(Long userId);
    Optional<LearningRoadmap> findTopByUserIdAndRoleIdAndCurrentTrueOrderByVersionNumberDesc(Long userId, Long roleId);
    Optional<LearningRoadmap> findByAttemptIdAndUserId(Long attemptId, Long userId);
    List<LearningRoadmap> findByUserIdAndRoleIdOrderByVersionNumberDesc(Long userId, Long roleId);
    List<LearningRoadmap> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    int countByUserIdAndRoleId(Long userId, Long roleId);
}
