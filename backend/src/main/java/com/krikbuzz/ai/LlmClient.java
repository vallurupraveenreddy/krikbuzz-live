package com.krikbuzz.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Thin wrapper over Gemini or Groq. The API key stays on the server and is never sent to the browser. */
@Component
public class LlmClient {
    private final String provider, apiKey, model;
    private final ObjectMapper mapper;
    private final AiQuotaGuard quota;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public LlmClient(@Value("${app.ai.provider}") String provider, @Value("${app.ai.api-key}") String apiKey,
                     @Value("${app.ai.model}") String model, ObjectMapper mapper, AiQuotaGuard quota) {
        this.provider = provider; this.apiKey = apiKey; this.model = model; this.mapper = mapper; this.quota = quota;
    }

    public boolean available() { return apiKey != null && !apiKey.isBlank(); }

    public String complete(String system, String user, int timeoutSeconds) throws Exception {
        return complete(system, user, timeoutSeconds, false);
    }

    public String complete(String system, String user, int timeoutSeconds,
                           boolean commentary) throws Exception {
        if (!available()) throw new IllegalStateException("AI provider not configured");
        if (!quota.allow(commentary))
            throw new IllegalStateException("AI quota unavailable");

        HttpRequest req;
        if ("groq".equalsIgnoreCase(provider)) {
            Map<String, Object> body = Map.of("model", model, "temperature", 0.3,
                    "max_completion_tokens", 300,
                    "reasoning_effort", "low",
                    "messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
            req = HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                    .timeout(Duration.ofSeconds(timeoutSeconds)).header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        } else {
            Map<String, Object> body = Map.of(
                    "system_instruction", Map.of("parts", List.of(Map.of("text", system))),
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", user)))),
                    "generationConfig", Map.of("temperature", 0.3, "maxOutputTokens", 300));
            req = HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"))
                    .timeout(Duration.ofSeconds(timeoutSeconds)).header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        }
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 429) {
            long delay = 60;

            try {
                delay = Long.parseLong(
                    res.headers().firstValue("Retry-After").orElse("60"));
            } catch (NumberFormatException ignored) {
            }

            quota.cooldown(delay + 1);
            throw new IllegalStateException("AI HTTP 429: cooldown activated");
        }

        if (res.statusCode() / 100 != 2) throw new IllegalStateException("AI HTTP " + res.statusCode());
        JsonNode n = mapper.readTree(res.body());
        String text = "groq".equalsIgnoreCase(provider)
                ? n.path("choices").path(0).path("message").path("content").asText("")
                : n.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
        if (text.isBlank()) throw new IllegalStateException("Empty AI response");
        return text.trim();
    }
}
