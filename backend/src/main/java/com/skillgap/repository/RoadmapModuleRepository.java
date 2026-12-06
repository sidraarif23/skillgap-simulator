package com.skillgap.repository;

import com.skillgap.model.RoadmapModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoadmapModuleRepository extends JpaRepository<RoadmapModule, Long> {
    List<RoadmapModule> findByRoadmapIdOrderByModuleOrderAscIdAsc(Long roadmapId);
    Optional<RoadmapModule> findByIdAndRoadmapUserId(Long id, Long userId);
}
