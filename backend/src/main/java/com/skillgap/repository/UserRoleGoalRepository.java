package com.skillgap.repository;

import com.skillgap.model.UserRoleGoal;
import com.skillgap.model.enums.GoalStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRoleGoalRepository extends JpaRepository<UserRoleGoal, Long> {
    List<UserRoleGoal> findByUserIdOrderByPrimaryDescSelectedAtDesc(Long userId);
    List<UserRoleGoal> findByUserIdAndStatusOrderByPrimaryDescSelectedAtDesc(Long userId, GoalStatus status);
    Optional<UserRoleGoal> findByUserIdAndRoleId(Long userId, Long roleId);
}
