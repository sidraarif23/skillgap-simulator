package com.skillgap.repository;

import com.skillgap.model.JobDescriptionSkillMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobDescriptionSkillMatchRepository extends JpaRepository<JobDescriptionSkillMatch, Long> {
    List<JobDescriptionSkillMatch> findByAnalysisIdOrderByIdAsc(Long analysisId);
}
