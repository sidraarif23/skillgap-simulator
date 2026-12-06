package com.skillgap.service;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

class ResourceUrlVerifierTests {

    @Test
    void rejectsUntrustedNonHttpsAndBrokenUrlsAndAcceptsVerifiedTrustedUrls() {
        ResourceUrlVerifier verifier = new ResourceUrlVerifier(true, 1000) {
            @Override
            protected boolean probeHttpReachability(URI uri) {
                // Deterministic stub for unit test: broken path fails live check, valid official paths succeed
                return !uri.getPath().contains("does-not-exist-404");
            }
        };

        ResourceUrlVerifier.UrlVerificationResult trustedOk = verifier.verifyUrl("https://dev.java/learn/");
        assertTrue(trustedOk.verified());
        assertEquals("https://dev.java/learn/", trustedOk.safeUrl());

        ResourceUrlVerifier.UrlVerificationResult pgOk = verifier.verifyUrl("https://www.postgresql.org/docs/current/tutorial-join.html");
        assertTrue(pgOk.verified());

        ResourceUrlVerifier.UrlVerificationResult untrusted = verifier.verifyUrl("https://fabricated-random-blog.example.com/guide");
        assertFalse(untrusted.verified());
        assertEquals("", untrusted.safeUrl());

        ResourceUrlVerifier.UrlVerificationResult nonHttps = verifier.verifyUrl("http://dev.java/learn/");
        assertFalse(nonHttps.verified());
        assertEquals("", nonHttps.safeUrl());

        ResourceUrlVerifier.UrlVerificationResult deadLink = verifier.verifyUrl("https://dev.java/does-not-exist-404");
        assertFalse(deadLink.verified());
        assertEquals("", deadLink.safeUrl());
    }
}
