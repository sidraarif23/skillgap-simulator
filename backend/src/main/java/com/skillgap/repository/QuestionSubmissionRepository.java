package com.skillgap.repository;

import com.skillgap.model.QuestionSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface QuestionSubmissionRepository extends JpaRepository<QuestionSubmission, Long> {
    List<QuestionSubmission> findByAttemptIdOrderByIdAsc(Long attemptId);
    Optional<QuestionSubmission> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);
}
