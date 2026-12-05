package com.skillgap.service;

import com.skillgap.dto.AuthDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
class PasswordResetServiceTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private PasswordResetService passwordResetService;

    @Test
    void forgotAndResetPasswordFlowUpdatesPasswordAndInvalidatesTokenReuse() {
        authService.register(new AuthDtos.RegisterRequest(
                "Reset Tester", "reset.tester@example.com", "oldpass123", UserRole.STUDENT));

        AuthDtos.ForgotPasswordResponse forgot = passwordResetService.requestReset("reset.tester@example.com");
        assertNotNull(forgot.devResetCode());
        assertEquals(6, forgot.devResetCode().length());

        // Wrong code is rejected
        String wrongCode = "000000".equals(forgot.devResetCode()) ? "111111" : "000000";
        ApiException invalidCode = assertThrows(ApiException.class, () ->
                passwordResetService.resetPassword(new AuthDtos.ResetPasswordRequest(
                        "reset.tester@example.com", wrongCode, "newpass456")));
        assertEquals(HttpStatus.BAD_REQUEST, invalidCode.getStatus());

        // Valid code updates password
        AuthDtos.MessageResponse reset = passwordResetService.resetPassword(new AuthDtos.ResetPasswordRequest(
                "reset.tester@example.com", forgot.devResetCode(), "newpass456"));
        assertTrue(reset.message().contains("successful"));

        // Old password fails, new password works
        assertThrows(ApiException.class, () ->
                authService.login(new AuthDtos.LoginRequest("reset.tester@example.com", "oldpass123")));
        AuthDtos.AuthResponse loggedIn = authService.login(
                new AuthDtos.LoginRequest("reset.tester@example.com", "newpass456"));
        assertNotNull(loggedIn.token());

        // Token cannot be reused
        assertThrows(ApiException.class, () ->
                passwordResetService.resetPassword(new AuthDtos.ResetPasswordRequest(
                        "reset.tester@example.com", forgot.devResetCode(), "anotherpass789")));
    }

    @Test
    void forgotPasswordForUnknownEmailReturnsGenericMessageWithoutCode() {
        AuthDtos.ForgotPasswordResponse res = passwordResetService.requestReset("nobody@example.com");
        assertNull(res.devResetCode());
        assertTrue(res.message().contains("If an account exists"));
    }
}
