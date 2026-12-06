package com.skillgap.repository;

import com.skillgap.model.ModuleProgress;
import com.skillgap.model.enums.ModuleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ModuleProgressRepository extends JpaRepository<ModuleProgress, Long> {
    List<ModuleProgress> findByUserIdAndModuleIdIn(Long userId, List<Long> moduleIds);
    Optional<ModuleProgress> findByModuleIdAndUserId(Long moduleId, Long userId);
    List<ModuleProgress> findByUserIdAndStatusOrderByCompletedAtDescIdDesc(Long userId, ModuleStatus status);

    @Query("SELECT mp FROM ModuleProgress mp JOIN FETCH mp.module m JOIN FETCH m.skill JOIN FETCH m.roadmap r JOIN FETCH r.role WHERE mp.user.id = :userId AND mp.status = :status ORDER BY mp.completedAt DESC, mp.id DESC")
    List<ModuleProgress> findCompletedWithDetailsByUserId(@Param("userId") Long userId, @Param("status") ModuleStatus status);
}
