package com.skillgap.repository;

import com.skillgap.model.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    boolean existsByTitle(String title);
    boolean existsBySkillIdAndNormalizedTitle(Long skillId, String normalizedTitle);
    List<Question> findBySkillIdInAndPracticeOnlyFalseOrderByIdAsc(List<Long> skillIds);
    List<Question> findBySkillIdAndPracticeOnlyTrueOrderByDifficultyAscIdAsc(Long skillId);
    List<Question> findBySkillIdAndPracticeOnlyFalse(Long skillId);
    List<Question> findBySkillIdAndRoleIdAndPracticeOnlyFalseOrderByIdAsc(Long skillId, Long roleId);
    List<Question> findBySkillIdAndRoleIdIsNullAndPracticeOnlyFalseOrderByIdAsc(Long skillId);
    List<Question> findByRoleIdAndPracticeOnlyFalseOrderByIdAsc(Long roleId);

    @Query("SELECT q.skill.id, q.practiceOnly, COUNT(q) FROM Question q WHERE q.skill.id IN :skillIds GROUP BY q.skill.id, q.practiceOnly")
    List<Object[]> countBySkillIdInGroupedByPracticeOnly(@Param("skillIds") Collection<Long> skillIds);
}
