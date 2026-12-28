package com.safetyalert.alerts.triage;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the language model, from {@code app.triage} (environment variables {@code AI_BASE_URL},
 * {@code AI_API_KEY} and {@code AI_MODEL}). Without a key and a model the AI is off and the rules are used.
 *
 * @param baseUrl        an OpenAI-compatible API, for example Groq, OpenRouter or Gemini
 * @param timeout        longest wait for the model before the rules answer instead
 * @param perUserPerMinute triage requests allowed per user per minute, to protect the free quota
 */
@ConfigurationProperties("app.triage")
public record TriageProperties(String baseUrl, String apiKey, String model, Duration timeout, int perUserPerMinute) {

    public TriageProperties {
        baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
        timeout = timeout == null ? Duration.ofSeconds(4) : timeout;
        perUserPerMinute = perUserPerMinute <= 0 ? 10 : perUserPerMinute;
    }

    boolean aiEnabled() {
        return hasText(baseUrl) && hasText(apiKey) && hasText(model);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
