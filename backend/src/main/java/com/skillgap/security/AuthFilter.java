package com.skillgap.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Checks Bearer tokens on protected /api/** endpoints, attaches the authenticated user ID,
 * and applies defensive HTTP security headers.
 */
@Component
@Order(1)
public class AuthFilter extends OncePerRequestFilter {

    public static final String USER_ID_ATTR = "authenticatedUserId";
    public static final String USER_ROLE_ATTR = "authenticatedUserRole";
    private static final Pattern ROLE_SKILLS_PATH = Pattern.compile("^/api/roles/\\d+/skills$");
    private static final Pattern ROLE_ASSESSMENT_STATUS_PATH = Pattern.compile("^/api/roles/\\d+/assessment/status$");

    private final TokenService tokenService;

    public AuthFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (path.startsWith("/api/")) {
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
            response.setHeader("X-Frame-Options", "DENY");
            if (path.startsWith("/api/auth/")) {
                response.setHeader("Cache-Control", "no-store");
            }
        }

        String header = request.getHeader("Authorization");
        String token = (header != null && header.startsWith("Bearer ")) ? header.substring(7).trim() : null;
        Optional<TokenService.TokenClaims> claims = tokenService.verifyToken(token);
        claims.ifPresent(c -> {
            request.setAttribute(USER_ID_ATTR, c.userId());
            request.setAttribute(USER_ROLE_ATTR, c.role());
        });

        // Allow CORS preflight, public auth endpoints, public role catalog GETs, SQL sandbox schema, and H2 console
        if ("OPTIONS".equalsIgnoreCase(method)
                || path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/google")
                || path.equals("/api/auth/config")
                || path.equals("/api/auth/forgot-password")
                || path.equals("/api/auth/reset-password")
                || isPublicRoleRead(method, path)
                || path.startsWith("/api/sandbox/")
                || path.startsWith("/h2-console")
                || !path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        if (claims.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Missing or invalid authentication token.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isPublicRoleRead(String method, String path) {
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        return path.equals("/api/roles")
                || path.equals("/api/roles/popular")
                || path.equals("/api/roles/search")
                || path.equals("/api/roles/skills/catalog")
                || ROLE_SKILLS_PATH.matcher(path).matches()
                || ROLE_ASSESSMENT_STATUS_PATH.matcher(path).matches();
    }
}
