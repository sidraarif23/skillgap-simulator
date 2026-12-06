package com.skillgap.repository;

import com.skillgap.model.AiRoleAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiRoleAnalysisRepository extends JpaRepository<AiRoleAnalysis, Long> {
    Optional<AiRoleAnalysis> findByCacheKey(String cacheKey);
}
