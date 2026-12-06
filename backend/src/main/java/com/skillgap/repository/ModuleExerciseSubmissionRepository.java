package com.skillgap.repository;

import com.skillgap.model.ModuleExerciseSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ModuleExerciseSubmissionRepository extends JpaRepository<ModuleExerciseSubmission, Long> {
    List<ModuleExerciseSubmission> findByUserIdAndExerciseIdIn(Long userId, List<Long> exerciseIds);
    Optional<ModuleExerciseSubmission> findByExerciseIdAndUserId(Long exerciseId, Long userId);
}
