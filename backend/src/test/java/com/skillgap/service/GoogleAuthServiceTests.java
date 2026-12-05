package com.skillgap.service;

import com.skillgap.dto.AuthDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.User;
import com.skillgap.model.enums.UserRole;
import com.skillgap.repository.UserRepository;
import com.skillgap.security.GoogleTokenVerifierService;
import com.skillgap.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("dev")
class GoogleAuthServiceTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @MockitoBean
    private GoogleTokenVerifierService googleTokenVerifierService;

    @Test
    void googleSignInCreatesStudentAndReusesExistingUserOnRepeatLogin() {
        when(googleTokenVerifierService.verify("valid-google-jwt"))
                .thenReturn(new GoogleTokenVerifierService.GoogleUserPayload(
                        "google-sub-1001", "ananya.google@example.com", "Ananya Google"));

        AuthDtos.AuthResponse first = authService.authenticateWithGoogle("valid-google-jwt");
        assertNotNull(first.token());
        assertTrue(tokenService.verifyToken(first.token()).isPresent());
        assertEquals("ananya.google@example.com", first.user().email());
        assertEquals(UserRole.STUDENT, first.user().userRole());

        User saved = userRepository.findByGoogleSub("google-sub-1001").orElseThrow();
        assertEquals("GOOGLE", saved.getAuthProvider());

        // Second login with same Google subject should reuse the same account
        AuthDtos.AuthResponse second = authService.authenticateWithGoogle("valid-google-jwt");
        assertEquals(first.user().id(), second.user().id());

        // Password login with a random password should remind Google-only users to use Google Sign-In
        ApiException ex = assertThrows(ApiException.class, () ->
                authService.login(new AuthDtos.LoginRequest("ananya.google@example.com", "wrongpass")));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertTrue(ex.getMessage().contains("Google Sign-In"));
    }

    @Test
    void googleSignInLinksExistingLocalAccountAndRejectsConflictingSub() {
        authService.register(new AuthDtos.RegisterRequest(
                "Riya Local", "riya.local@example.com", "password123", UserRole.STUDENT));

        when(googleTokenVerifierService.verify("riya-token"))
                .thenReturn(new GoogleTokenVerifierService.GoogleUserPayload(
                        "google-sub-2002", "riya.local@example.com", "Riya Local"));

        AuthDtos.AuthResponse linked = authService.authenticateWithGoogle("riya-token");
        assertEquals("riya.local@example.com", linked.user().email());

        User updated = userRepository.findByEmailIgnoreCase("riya.local@example.com").orElseThrow();
        assertEquals("google-sub-2002", updated.getGoogleSub());

        when(googleTokenVerifierService.verify("impostor-token"))
                .thenReturn(new GoogleTokenVerifierService.GoogleUserPayload(
                        "google-sub-9999", "riya.local@example.com", "Other User"));

        ApiException conflict = assertThrows(ApiException.class, () ->
                authService.authenticateWithGoogle("impostor-token"));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatus());
    }
}

