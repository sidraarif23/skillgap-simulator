package com.skillgap.repository;

import com.skillgap.model.SkillResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface SkillResultRepository extends JpaRepository<SkillResult, Long> {
    List<SkillResult> findByAttemptIdOrderByIdAsc(Long attemptId);
    List<SkillResult> findByAttemptIdInOrderByIdAsc(Collection<Long> attemptIds);
}
