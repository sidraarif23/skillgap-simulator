package com.skillgap.dto;

import com.skillgap.model.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, max = 100) String password,
            UserRole userRole
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record GoogleLoginRequest(
            @NotBlank String credential
    ) {}

    public record AuthConfigResponse(
            String googleClientId
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank @Email String email
    ) {}

    public record ForgotPasswordResponse(
            String message,
            String devResetCode
    ) {}

    public record ResetPasswordRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, max = 20) String code,
            @NotBlank @Size(min = 6, max = 100) String newPassword
    ) {}

    public record MessageResponse(
            String message
    ) {}

    public record UserSummary(
            Long id,
            String fullName,
            String email,
            UserRole userRole
    ) {}

    public record AuthResponse(
            String token,
            UserSummary user
    ) {}
}
