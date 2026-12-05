package com.skillgap.security;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.skillgap.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Verifies Google Identity Services ID tokens (JWT credentials) against Google's public keys
 * and ensures audience, issuer, expiration, and verified email claims are valid.
 */
@Service
public class GoogleTokenVerifierService {

    private final String clientId;
    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifierService(@Value("${app.auth.google-client-id:}") String clientId) {
        this.clientId = clientId != null ? clientId.trim() : "";
        this.verifier = this.clientId.isEmpty()
                ? null
                : new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                        .setAudience(List.of(this.clientId))
                        .build();
    }

    public String getClientId() {
        return clientId;
    }

    public GoogleUserPayload verify(String idTokenString) {
        if (verifier == null) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Google Sign-In is not configured yet. Set GOOGLE_CLIENT_ID in .env and restart the backend."
            );
        }
        if (idTokenString == null || idTokenString.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Google credential token is required.");
        }

        try {
            GoogleIdToken idToken = verifier.verify(idTokenString.trim());
            if (idToken == null) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired Google ID token.");
            }
            GoogleIdToken.Payload payload = idToken.getPayload();
            if (!Boolean.TRUE.equals(payload.getEmailVerified())) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Google account email is not verified.");
            }
            String email = payload.getEmail();
            String sub = payload.getSubject();
            if (email == null || email.isBlank() || sub == null || sub.isBlank()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Google token is missing required user claims.");
            }
            Object nameClaim = payload.get("name");
            String fullName = (nameClaim != null && !String.valueOf(nameClaim).isBlank())
                    ? String.valueOf(nameClaim).trim()
                    : email.split("@")[0];
            if (fullName.length() > 120) {
                fullName = fullName.substring(0, 120);
            }
            return new GoogleUserPayload(sub, email.trim().toLowerCase(), fullName);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Failed to verify Google ID token.");
        }
    }

    public record GoogleUserPayload(String sub, String email, String fullName) {
    }
}

