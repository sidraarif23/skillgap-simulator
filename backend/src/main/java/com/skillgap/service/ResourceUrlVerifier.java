package com.skillgap.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Validates learning resource URLs against a trusted domain allowlist and
 * optionally performs lightweight live HTTP reachability verification so broken
 * or fabricated URLs are never persisted.
 */
@Service
public class ResourceUrlVerifier {

    private static final Logger log = LoggerFactory.getLogger(ResourceUrlVerifier.class);

    private static final List<String> TRUSTED_ROOT_DOMAINS = List.of(
            "dev.java",
            "docs.oracle.com",
            "docs.spring.io",
            "developer.mozilla.org",
            "postgresql.org",
            "docs.python.org",
            "peps.python.org",
            "react.dev",
            "nodejs.org",
            "typescriptlang.org",
            "docs.docker.com",
            "kubernetes.io",
            "scikit-learn.org",
            "pandas.pydata.org",
            "pytorch.org",
            "owasp.org",
            "freecodecamp.org",
            "geeksforgeeks.org",
            "git-scm.com",
            "learn.microsoft.com",
            "cloud.google.com",
            "docs.aws.amazon.com",
            "roadmap.sh"
    );

    private final boolean verifyLiveUrls;
    private final int timeoutMs;
    private final HttpClient httpClient;
    private final Map<String, UrlVerificationResult> cache = new ConcurrentHashMap<>();

    public ResourceUrlVerifier(
            @Value("${app.roadmap.verify-urls:true}") boolean verifyLiveUrls,
            @Value("${app.roadmap.url-verify-timeout-ms:2500}") int timeoutMs) {
        this.verifyLiveUrls = verifyLiveUrls;
        this.timeoutMs = Math.max(500, timeoutMs);
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofMillis(this.timeoutMs))
                .build();
    }

    public record UrlVerificationResult(String safeUrl, boolean verified, String reason) {}

    public UrlVerificationResult verifyUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return new UrlVerificationResult("", false, "No external URL provided.");
        }
        String trimmed = rawUrl.trim();
        UrlVerificationResult cached = cache.get(trimmed);
        if (cached != null) {
            return cached;
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            return new UrlVerificationResult("", false, "Malformed URL syntax.");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) || host.isBlank()) {
            return new UrlVerificationResult("", false, "Only HTTPS URLs with a valid host are allowed.");
        }

        if (!isTrustedDomain(host)) {
            log.debug("Blocked untrusted resource URL host '{}': {}", host, trimmed);
            UrlVerificationResult blocked = new UrlVerificationResult("", false, "Domain not in trusted learning sources allowlist.");
            cache.put(trimmed, blocked);
            return blocked;
        }

        if (!verifyLiveUrls) {
            // In offline/dev test mode, allowlisted canonical URLs pass format & domain checks cleanly
            UrlVerificationResult offlineAllowed = new UrlVerificationResult(trimmed, true, "Trusted domain verified.");
            cache.put(trimmed, offlineAllowed);
            return offlineAllowed;
        }

        boolean reachable = probeHttpReachability(uri);
        UrlVerificationResult result = reachable
                ? new UrlVerificationResult(trimmed, true, "HTTP reachable.")
                : new UrlVerificationResult("", false, "External URL failed live reachability check.");
        cache.put(trimmed, result);
        return result;
    }

    public boolean isTrustedDomain(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        for (String root : TRUSTED_ROOT_DOMAINS) {
            if (lower.equals(root) || lower.endsWith("." + root)) {
                return true;
            }
        }
        return false;
    }

    protected boolean probeHttpReachability(URI uri) {
        try {
            HttpRequest headReq = HttpRequest.newBuilder(uri)
                    .method("HEAD", HttpRequest.BodyPublishers.noBody())
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("User-Agent", "SkillGapSimulator-LinkVerifier/1.0")
                    .build();
            HttpResponse<Void> headRes = httpClient.send(headReq, HttpResponse.BodyHandlers.discarding());
            int code = headRes.statusCode();
            if (code >= 200 && code < 400) {
                return true;
            }
            if (code == 403 || code == 405) {
                HttpRequest getReq = HttpRequest.newBuilder(uri)
                        .GET()
                        .timeout(Duration.ofMillis(timeoutMs))
                        .header("User-Agent", "SkillGapSimulator-LinkVerifier/1.0")
                        .build();
                HttpResponse<Void> getRes = httpClient.send(getReq, HttpResponse.BodyHandlers.discarding());
                return getRes.statusCode() >= 200 && getRes.statusCode() < 400;
            }
            return false;
        } catch (Exception ex) {
            log.debug("URL probe failed for {}: {}", uri, ex.getMessage());
            return false;
        }
    }
}
