package com.skillgap.repository;

import com.skillgap.model.AttemptQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttemptQuestionRepository extends JpaRepository<AttemptQuestion, Long> {
    List<AttemptQuestion> findByAttemptIdOrderByDisplayOrderAsc(Long attemptId);
    boolean existsByAttemptIdAndQuestionId(Long attemptId, Long questionId);
}
