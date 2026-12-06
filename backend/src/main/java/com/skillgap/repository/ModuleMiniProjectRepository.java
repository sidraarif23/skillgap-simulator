package com.skillgap.repository;

import com.skillgap.model.ModuleMiniProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ModuleMiniProjectRepository extends JpaRepository<ModuleMiniProject, Long> {
    List<ModuleMiniProject> findByModuleIdIn(List<Long> moduleIds);
    Optional<ModuleMiniProject> findByModuleId(Long moduleId);
    Optional<ModuleMiniProject> findByIdAndModuleRoadmapUserId(Long id, Long userId);
}
