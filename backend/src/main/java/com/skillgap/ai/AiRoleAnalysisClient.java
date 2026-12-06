package com.skillgap.ai;

/**
 * Provider-agnostic interface for requesting structured JSON role analysis from an LLM.
 */
public interface AiRoleAnalysisClient {

    boolean isConfigured();

    String getProviderName();

    String getModelName();

    /**
     * Calls the configured LLM provider and returns raw JSON text representing the role analysis.
     */
    String requestStructuredRoleAnalysis(String systemPrompt, String userPrompt);

    /**
     * Calls the configured LLM provider for any structured JSON output (e.g., generated assessments).
     */
    default String requestStructuredJson(String systemPrompt, String userPrompt) {
        return requestStructuredRoleAnalysis(systemPrompt, userPrompt);
    }
}
