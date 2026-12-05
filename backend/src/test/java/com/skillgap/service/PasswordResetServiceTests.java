package com.skillgap.service;

import com.skillgap.dto.AuthDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.mail.host=smtp.test.local")
@ActiveProfiles("dev")
class PasswordResetServiceTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private PasswordResetService passwordResetService;

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void forgotAndResetPasswordEmailsCodeAndInvalidatesTokenReuse() {
        authService.register(new AuthDtos.RegisterRequest(
                "Reset Tester", "reset.tester@example.com", "oldpass123", UserRole.STUDENT));

        AuthDtos.ForgotPasswordResponse forgot = passwordResetService.requestReset("reset.tester@example.com");
        assertTrue(forgot.message().contains("If an account exists"));

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(mailCaptor.capture());

        SimpleMailMessage sent = mailCaptor.getValue();
        assertNotNull(sent.getTo());
        assertEquals("reset.tester@example.com", sent.getTo()[0]);
        assertNotNull(sent.getText());

        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(sent.getText());
        assertTrue(matcher.find(), "Expected a 6-digit code in the email body");
        String emailedCode = matcher.group(1);

        // Wrong code is rejected
        String wrongCode = "000000".equals(emailedCode) ? "111111" : "000000";
        ApiException invalidCode = assertThrows(ApiException.class, () ->
                passwordResetService.resetPassword(new AuthDtos.ResetPasswordRequest(
                        "reset.tester@example.com", wrongCode, "newpass456")));
        assertEquals(HttpStatus.BAD_REQUEST, invalidCode.getStatus());

        // Valid emailed code updates password
        AuthDtos.MessageResponse reset = passwordResetService.resetPassword(new AuthDtos.ResetPasswordRequest(
                "reset.tester@example.com", emailedCode, "newpass456"));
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
                        "reset.tester@example.com", emailedCode, "anotherpass789")));
    }

    @Test
    void forgotPasswordForUnknownEmailDoesNotSendMail() {
        clearInvocations(mailSender);
        AuthDtos.ForgotPasswordResponse res = passwordResetService.requestReset("nobody@example.com");
        assertTrue(res.message().contains("If an account exists"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}
