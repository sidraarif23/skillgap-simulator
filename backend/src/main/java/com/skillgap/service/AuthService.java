package com.skillgap.service;

import com.skillgap.dto.AuthDtos;
import com.skillgap.exception.ApiException;
import com.skillgap.model.User;
import com.skillgap.model.enums.UserRole;
import com.skillgap.repository.UserRepository;
import com.skillgap.security.GoogleTokenVerifierService;
import com.skillgap.security.TokenService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Handles student/trainer registration, login, Google Sign-In, and profile retrieval.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final GoogleTokenVerifierService googleTokenVerifierService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService,
                       GoogleTokenVerifierService googleTokenVerifierService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.googleTokenVerifierService = googleTokenVerifierService;
    }

    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setUserRole(request.userRole() != null ? request.userRole() : UserRole.STUDENT);

        User saved = userRepository.save(user);
        return buildAuthResponse(saved);
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));

        if ("GOOGLE".equalsIgnoreCase(user.getAuthProvider())
                && !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "This account uses Google Sign-In. Please continue with Google.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        return buildAuthResponse(user);
    }

    public AuthDtos.AuthResponse authenticateWithGoogle(String credential) {
        GoogleTokenVerifierService.GoogleUserPayload googleUser = googleTokenVerifierService.verify(credential);

        User user = userRepository.findByGoogleSub(googleUser.sub())
                .or(() -> userRepository.findByEmailIgnoreCase(googleUser.email()))
                .orElse(null);

        if (user != null) {
            if (user.getGoogleSub() != null && !user.getGoogleSub().equals(googleUser.sub())) {
                throw new ApiException(HttpStatus.CONFLICT, "This email is already linked to a different Google account.");
            }
            if (user.getGoogleSub() == null) {
                user.setGoogleSub(googleUser.sub());
                user = userRepository.save(user);
            }
            return buildAuthResponse(user);
        }

        User newUser = new User();
        newUser.setFullName(googleUser.fullName());
        newUser.setEmail(googleUser.email());
        newUser.setPasswordHash(passwordEncoder.encode(UUID.randomUUID() + "-" + UUID.randomUUID()));
        newUser.setUserRole(UserRole.STUDENT);
        newUser.setAuthProvider("GOOGLE");
        newUser.setGoogleSub(googleUser.sub());

        User saved = userRepository.save(newUser);
        return buildAuthResponse(saved);
    }

    public String getGoogleClientId() {
        return googleTokenVerifierService.getClientId();
    }

    public AuthDtos.UserSummary getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        return new AuthDtos.UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getUserRole());
    }

    private AuthDtos.AuthResponse buildAuthResponse(User user) {
        String token = tokenService.createToken(user.getId(), user.getEmail(), user.getUserRole().name());
        AuthDtos.UserSummary summary = new AuthDtos.UserSummary(
                user.getId(), user.getFullName(), user.getEmail(), user.getUserRole()
        );
        return new AuthDtos.AuthResponse(token, summary);
    }
}
