package com.skillgap.controller;

import com.skillgap.dto.AuthDtos;
import com.skillgap.security.AuthFilter;
import com.skillgap.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/google")
    public ResponseEntity<AuthDtos.AuthResponse> googleLogin(@Valid @RequestBody AuthDtos.GoogleLoginRequest request) {
        return ResponseEntity.ok(authService.authenticateWithGoogle(request.credential()));
    }

    @GetMapping("/config")
    public ResponseEntity<AuthDtos.AuthConfigResponse> config() {
        return ResponseEntity.ok(new AuthDtos.AuthConfigResponse(authService.getGoogleClientId()));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDtos.UserSummary> me(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthFilter.USER_ID_ATTR);
        return ResponseEntity.ok(authService.getCurrentUser(userId));
    }
}
