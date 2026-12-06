package com.skillgap.repository;

import com.skillgap.model.ModuleExercise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ModuleExerciseRepository extends JpaRepository<ModuleExercise, Long> {
    List<ModuleExercise> findByModuleIdInOrderByExerciseOrderAscIdAsc(List<Long> moduleIds);
    List<ModuleExercise> findByModuleIdOrderByExerciseOrderAscIdAsc(Long moduleId);
    Optional<ModuleExercise> findByIdAndModuleRoadmapUserId(Long id, Long userId);
}
