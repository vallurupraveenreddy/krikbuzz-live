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

    
    @Value("${CF_ACCOUNT_ID:}")
    private String cfAccount;

    @Value("${CF_API_TOKEN:}")
    private String cfToken;

    @Value("${CF_MODEL:@cf/ibm-granite/granite-4.0-h-micro}")
    private String cfModel;

    private boolean cloudflareAvailable() {
        return cfAccount != null && !cfAccount.isBlank()
            && cfToken != null && !cfToken.isBlank();
    }

    private boolean primaryAvailable() {
        return apiKey != null && !apiKey.isBlank();
    }

    public boolean available() {
        return primaryAvailable() || cloudflareAvailable();
    }


    public String complete(String system, String user, int timeoutSeconds) throws Exception {
        return complete(system, user, timeoutSeconds, false);
    }

    public String complete(String system, String user, int timeoutSeconds,
                           boolean commentary) throws Exception {

        boolean preferCf = cloudflareAvailable()
            && (commentary || !primaryAvailable());

        try {
            return preferCf
                ? completeCloudflare(system, user, timeoutSeconds, commentary)
                : completePrimary(system, user, timeoutSeconds, commentary);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        } catch (Exception e) {
            if (preferCf && primaryAvailable())
                return completePrimary(system, user, timeoutSeconds, commentary);
            if (!preferCf && cloudflareAvailable())
                return completeCloudflare(system, user, timeoutSeconds, commentary);
            throw e;
        }
    }

    private String completePrimary(String system, String user,
            int timeoutSeconds, boolean commentary) throws Exception {
        if (!primaryAvailable())
            throw new IllegalStateException("Primary AI provider not configured");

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

    private String completeCloudflare(String system, String user,
            int timeoutSeconds, boolean commentary) throws Exception {

        int maxTokens = commentary ? 24 : 300;

        long estimate = (long) Math.ceil(
            (system.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
            + user.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
            + 100) * 1.542 + maxTokens * 10.158);

        var reservation = quota.reserveCloudflare(commentary, estimate);
        if (reservation == null)
            throw new IllegalStateException("Cloudflare quota unavailable");

        Map<String, Object> body = Map.of(
            "model", cfModel,
            "temperature", commentary ? 0.4 : 0.1,
            "max_tokens", maxTokens,
            "messages", List.of(
                Map.of("role", "system", "content", system),
                Map.of("role", "user", "content", user)));

        HttpRequest req = HttpRequest.newBuilder(URI.create(
            "https://api.cloudflare.com/client/v4/accounts/"
            + cfAccount + "/ai/v1/chat/completions"))
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + cfToken)
            .POST(HttpRequest.BodyPublishers.ofString(
                mapper.writeValueAsString(body))).build();

        var res = http.send(req, HttpResponse.BodyHandlers.ofString());

        if (res.statusCode() == 429) quota.cloudflareCooldown();

        if (res.statusCode() / 100 != 2)
            throw new IllegalStateException("Cloudflare HTTP " + res.statusCode());

        JsonNode n = mapper.readTree(res.body());

        double neurons = n.path("usage").path("neurons").asDouble(-1);
        if (neurons >= 0) quota.settleCloudflare(reservation, neurons);

        String text = n.path("choices").path(0)
            .path("message").path("content").asText("");

        if (text.isBlank())
            throw new IllegalStateException("Empty Cloudflare response");

        return text.trim();
    }

}
