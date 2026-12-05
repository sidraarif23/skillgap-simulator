package com.skillgap.service;

import com.skillgap.dto.AuthDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.PasswordResetToken;
import com.skillgap.model.User;
import com.skillgap.repository.PasswordResetTokenRepository;
import com.skillgap.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Handles password reset code generation, optional SMTP email delivery,
 * and single-use password reset verification.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String GENERIC_FORGOT_MSG =
            "If an account exists for that email, a 6-digit password reset code has been sent.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Optional<JavaMailSender> mailSender;
    private final String mailHost;
    private final String mailFrom;
    private final long ttlMinutes;
    private final boolean exposeFallbackCode;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.auth.reset-mail-from:noreply@skillgap.edu}") String mailFrom,
            @Value("${app.auth.reset-token-ttl-minutes:15}") long ttlMinutes,
            @Value("${app.auth.reset-fallback-preview:true}") boolean exposeFallbackCode) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = Optional.ofNullable(mailSenderProvider.getIfAvailable());
        this.mailHost = mailHost != null ? mailHost.trim() : "";
        this.mailFrom = mailFrom;
        this.ttlMinutes = ttlMinutes;
        this.exposeFallbackCode = exposeFallbackCode;
    }

    @Transactional
    public AuthDtos.ForgotPasswordResponse requestReset(String email) {
        String normalizedEmail = email.trim().toLowerCase();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (userOpt.isEmpty()) {
            return new AuthDtos.ForgotPasswordResponse(GENERIC_FORGOT_MSG, null);
        }

        User user = userOpt.get();
        tokenRepository.deleteByUserIdAndUsedAtIsNull(user.getId());

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(hashCode(user.getId(), code));
        resetToken.setExpiresAt(Instant.now().plus(ttlMinutes, ChronoUnit.MINUTES));
        tokenRepository.save(resetToken);

        if (isSmtpConfigured()) {
            sendResetEmail(user.getEmail(), code);
            return new AuthDtos.ForgotPasswordResponse(GENERIC_FORGOT_MSG, null);
        }

        log.info("[PASSWORD RESET] Reset code for {} (valid {} min): {}", user.getEmail(), ttlMinutes, code);
        String preview = exposeFallbackCode ? code : null;
        return new AuthDtos.ForgotPasswordResponse(GENERIC_FORGOT_MSG, preview);
    }

    @Transactional
    public AuthDtos.MessageResponse resetPassword(AuthDtos.ResetPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset code."));

        String hash = hashCode(user.getId(), request.code().trim());
        PasswordResetToken resetToken = tokenRepository
                .findByUserIdAndTokenHashAndUsedAtIsNull(user.getId(), hash)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset code."));

        if (resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reset code has expired. Please request a new one.");
        }

        resetToken.setUsedAt(Instant.now());
        tokenRepository.save(resetToken);

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        if ("GOOGLE".equalsIgnoreCase(user.getAuthProvider())) {
            user.setAuthProvider("BOTH");
        }
        userRepository.save(user);

        return new AuthDtos.MessageResponse("Password reset successful. You can now sign in with your new password.");
    }

    private boolean isSmtpConfigured() {
        return !mailHost.isEmpty() && mailSender.isPresent();
    }

    private void sendResetEmail(String toEmail, String code) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(toEmail);
            message.setSubject("SkillGap Simulator — Password Reset Code");
            message.setText(
                    "Your SkillGap Simulator password reset code is: " + code + "\n\n"
                    + "This code expires in " + ttlMinutes + " minutes. "
                    + "If you did not request a password reset, you can safely ignore this email."
            );
            mailSender.get().send(message);
        } catch (Exception ex) {
            log.error("Failed to send password reset email to {}", toEmail, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Unable to send password reset email right now.");
        }
    }

    private String hashCode(Long userId, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((userId + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to hash reset code", ex);
        }
    }
}

