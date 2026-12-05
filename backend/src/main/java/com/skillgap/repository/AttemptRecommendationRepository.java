package com.skillgap.repository;

import com.skillgap.model.AttemptRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttemptRecommendationRepository extends JpaRepository<AttemptRecommendation, Long> {
    List<AttemptRecommendation> findByAttemptIdOrderByIdAsc(Long attemptId);
    List<AttemptRecommendation> findByAttemptUserIdAndAttemptStatusOrderByIdAsc(Long userId, com.skillgap.model.enums.AttemptStatus status);
}
