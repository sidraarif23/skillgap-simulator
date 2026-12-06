package com.skillgap.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Spring RestClient-based LLM integration supporting Gemini and OpenAI-compatible APIs.
 * Configured strictly via backend environment variables so API keys never reach the frontend.
 */
@Service
public class RestAiRoleAnalysisClient implements AiRoleAnalysisClient {

    private static final Logger log = LoggerFactory.getLogger(RestAiRoleAnalysisClient.class);

    private final boolean enabled;
    private final String provider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public RestAiRoleAnalysisClient(
            @Value("${app.ai.enabled:true}") boolean enabled,
            @Value("${app.ai.provider:gemini}") String provider,
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.model:gemini-3.5-flash-lite}") String model,
            @Value("${app.ai.base-url:}") String baseUrl,
            @Value("${app.ai.timeout-seconds:45}") int timeoutSeconds,
            ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.provider = provider != null ? provider.trim().toLowerCase(Locale.ROOT) : "gemini";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model != null && !model.isBlank() ? model.trim() : "gemini-3.5-flash-lite";
        this.baseUrl = baseUrl != null ? baseUrl.trim() : "";
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = Math.max(3, timeoutSeconds) * 1000;
        factory.setConnectTimeout((int) Duration.ofMillis(timeoutMs).toMillis());
        factory.setReadTimeout((int) Duration.ofMillis(timeoutMs).toMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isConfigured() {
        return enabled && !apiKey.isEmpty();
    }

    @Override
    public String getProviderName() {
        return provider;
    }

    @Override
    public String getModelName() {
        return model;
    }

    @Override
    public String requestStructuredRoleAnalysis(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            throw new IllegalStateException("AI provider is disabled or AI_API_KEY is not configured.");
        }

        try {
            if ("openai".equals(provider)) {
                return callOpenAiCompatible(systemPrompt, userPrompt);
            }
            return callGemini(systemPrompt, userPrompt);
        } catch (RestClientResponseException ex) {
            log.warn("AI provider {} HTTP {} error (model={}): {}",
                    provider, ex.getStatusCode().value(), model, ex.getResponseBodyAsString());
            throw ex;
        } catch (Exception ex) {
            log.warn("AI provider {} call failed (model={}): {}", provider, model, ex.getMessage());
            throw ex;
        }
    }

    private String callGemini(String systemPrompt, String userPrompt) {
        String rootUrl = baseUrl.isEmpty() ? "https://generativelanguage.googleapis.com" : stripTrailingSlash(baseUrl);
        String url = rootUrl + "/v1beta/models/" + model + ":generateContent";

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(
                        Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))
                ),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "responseMimeType", "application/json"
                )
        );

        String responseBody = restClient.post()
                .uri(url)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            StringBuilder extracted = new StringBuilder();
            if (parts.isArray()) {
                for (JsonNode part : parts) {
                    if (part.path("thought").asBoolean(false)) {
                        continue;
                    }
                    String partText = part.path("text").asText("");
                    if (!partText.isBlank()) {
                        extracted.append(partText);
                    }
                }
            }
            String text = extracted.toString().trim();
            if (text.isBlank()) {
                throw new IllegalStateException("Empty content in Gemini response.");
            }
            return text;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract JSON from Gemini response.", ex);
        }
    }

    private String callOpenAiCompatible(String systemPrompt, String userPrompt) {
        String rootUrl = baseUrl.isEmpty() ? "https://api.openai.com" : stripTrailingSlash(baseUrl);
        String url = rootUrl.endsWith("/v1")
                ? rootUrl + "/chat/completions"
                : rootUrl + "/v1/chat/completions";

        Map<String, Object> body = Map.of(
                "model", model,
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        String responseBody = restClient.post()
                .uri(url)
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String text = root.path("choices").path(0).path("message").path("content").asText("");
            if (text.isBlank()) {
                throw new IllegalStateException("Empty content in OpenAI response.");
            }
            return text;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract JSON from OpenAI response.", ex);
        }
    }

    private String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
