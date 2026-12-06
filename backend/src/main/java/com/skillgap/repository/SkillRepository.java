package com.skillgap.repository;

import com.skillgap.model.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {
    Optional<Skill> findByCode(String code);
    Optional<Skill> findByNameIgnoreCase(String name);
    boolean existsByCode(String code);
    List<Skill> findAllByOrderByIdAsc();
    List<Skill> findByCodeIn(Collection<String> codes);
}
