package com.skillgap.repository;

import com.skillgap.model.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    boolean existsByTitle(String title);
    List<Question> findBySkillIdInAndPracticeOnlyFalseOrderByIdAsc(List<Long> skillIds);
    List<Question> findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(Long skillId);
    List<Question> findBySkillIdAndPracticeOnlyFalse(Long skillId);
}
