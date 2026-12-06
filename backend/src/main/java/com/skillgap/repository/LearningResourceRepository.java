package com.skillgap.repository;

import com.skillgap.model.LearningResource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LearningResourceRepository extends JpaRepository<LearningResource, Long> {
    List<LearningResource> findByModuleIdInOrderByIdAsc(List<Long> moduleIds);
    List<LearningResource> findByModuleIdOrderByIdAsc(Long moduleId);
}
