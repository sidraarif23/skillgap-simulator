package com.skillgap.repository;

import com.skillgap.model.JobDescriptionAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobDescriptionAnalysisRepository extends JpaRepository<JobDescriptionAnalysis, Long> {
    List<JobDescriptionAnalysis> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    Optional<JobDescriptionAnalysis> findByIdAndUserId(Long id, Long userId);
}
