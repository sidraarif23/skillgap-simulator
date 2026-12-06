package com.skillgap.repository;

import com.skillgap.model.UserAccomplishment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccomplishmentRepository extends JpaRepository<UserAccomplishment, Long> {
    List<UserAccomplishment> findByUserIdOrderByAccomplishmentDateDescIdDesc(Long userId);
    Optional<UserAccomplishment> findByIdAndUserId(Long id, Long userId);
}
