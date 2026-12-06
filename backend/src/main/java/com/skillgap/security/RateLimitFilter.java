package com.skillgap.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Lightweight fixed-window rate limiter protecting authentication endpoints from brute-force
 * and AI-backed generation/analysis endpoints from excessive requests or quota exhaustion.
 */
@Component
@Order(2)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Pattern AI_GENERATE_PATH = Pattern.compile("^/api/roles/\\d+/assessment/generate$");

    private final boolean enabled;
    private final int authPerMinute;
    private final int aiPerMinute;
    private final int maxTrackedKeys;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.auth-per-minute:30}") int authPerMinute,
            @Value("${app.rate-limit.ai-per-minute:25}") int aiPerMinute,
            @Value("${app.rate-limit.max-tracked-keys:5000}") int maxTrackedKeys) {
        this.enabled = enabled;
        this.authPerMinute = Math.max(1, authPerMinute);
        this.aiPerMinute = Math.max(1, aiPerMinute);
        this.maxTrackedKeys = Math.max(100, maxTrackedKeys);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String method = request.getMethod();

        LimitRule rule = resolveRule(method, path);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String actorKey = resolveActorKey(request, rule.scope());
        if (counters.size() >= maxTrackedKeys) {
            pruneExpiredWindows();
        }

        long currentMinuteBucket = Instant.now().getEpochSecond() / 60L;
        WindowCounter counter = counters.compute(actorKey, (k, existing) -> {
            if (existing == null || existing.minuteBucket != currentMinuteBucket) {
                return new WindowCounter(currentMinuteBucket, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });

        int count = counter.count.get();
        int remaining = Math.max(0, rule.limit() - count);
        response.setHeader("X-RateLimit-Limit", String.valueOf(rule.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));

        if (count > rule.limit()) {
            long secondsRemaining = 60L - (Instant.now().getEpochSecond() % 60L);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(Math.max(1L, secondsRemaining)));
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Rate limit exceeded for " + rule.scope()
                    + " requests. Please wait a moment and try again.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private LimitRule resolveRule(String method, String path) {
        if (!"POST".equalsIgnoreCase(method)) {
            return null;
        }
        if (path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/google")
                || path.equals("/api/auth/forgot-password")
                || path.equals("/api/auth/reset-password")) {
            return new LimitRule("auth", authPerMinute);
        }
        if (path.equals("/api/roles/analyze")
                || AI_GENERATE_PATH.matcher(path).matches()
                || path.equals("/api/roadmaps/generate")
                || path.equals("/api/job-analyses")) {
            return new LimitRule("ai", aiPerMinute);
        }
        return null;
    }

    private String resolveActorKey(HttpServletRequest request, String scope) {
        Object userIdAttr = request.getAttribute(AuthFilter.USER_ID_ATTR);
        if (userIdAttr != null && "ai".equals(scope)) {
            return scope + ":user:" + userIdAttr;
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String ip = (forwardedFor != null && !forwardedFor.isBlank())
                ? forwardedFor.split(",")[0].trim()
                : request.getRemoteAddr();
        return scope + ":ip:" + (ip != null ? ip : "unknown");
    }

    private void pruneExpiredWindows() {
        long currentBucket = Instant.now().getEpochSecond() / 60L;
        counters.entrySet().removeIf(entry -> entry.getValue().minuteBucket < currentBucket);
    }

    private record LimitRule(String scope, int limit) {
    }

    private static final class WindowCounter {
        final long minuteBucket;
        final AtomicInteger count;

        WindowCounter(long minuteBucket, AtomicInteger count) {
            this.minuteBucket = minuteBucket;
            this.count = count;
        }
    }
}
