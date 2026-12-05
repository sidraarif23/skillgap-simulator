package com.skillgap.repository;

import com.skillgap.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    Optional<PasswordResetToken> findByUserIdAndTokenHashAndUsedAtIsNull(Long userId, String tokenHash);
    void deleteByUserIdAndUsedAtIsNull(Long userId);
}

