package com.skillgap.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Checks Bearer tokens on protected /api/** endpoints and attaches the authenticated user ID.
 */
@Component
public class AuthFilter extends OncePerRequestFilter {

    public static final String USER_ID_ATTR = "authenticatedUserId";
    public static final String USER_ROLE_ATTR = "authenticatedUserRole";

    private final TokenService tokenService;

    public AuthFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        // Allow CORS preflight, login/register/google/password-reset auth, roles catalog, SQL sandbox schema preview, and H2 console
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())
                || path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/google")
                || path.equals("/api/auth/config")
                || path.equals("/api/auth/forgot-password")
                || path.equals("/api/auth/reset-password")
                || path.startsWith("/api/roles")
                || path.startsWith("/api/sandbox/")
                || path.startsWith("/h2-console")
                || !path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String header = request.getHeader("Authorization");
        String token = (header != null && header.startsWith("Bearer ")) ? header.substring(7).trim() : null;
        Optional<TokenService.TokenClaims> claims = tokenService.verifyToken(token);

        if (claims.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Missing or invalid authentication token.\"}");
            return;
        }

        request.setAttribute(USER_ID_ATTR, claims.get().userId());
        request.setAttribute(USER_ROLE_ATTR, claims.get().role());
        filterChain.doFilter(request, response);
    }
}
