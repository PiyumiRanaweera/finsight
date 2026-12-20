package com.piyumi.finsight_backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    private final RestClient restClient;
    private final boolean configured;

    public GeminiService(@Value("${app.gemini.api-key}") String apiKey,
                         @Value("${app.gemini.model}") String model) {
        // Without timeouts, a stalled AI call would hold a server thread forever
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(45));

        this.configured = !apiKey.isBlank();
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent")
                .defaultHeader("x-goog-api-key", apiKey)
                .build();
    }

    public String generate(String prompt) {
        return call(Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))));
    }

    /** Like generate, but the model is constrained to answer with valid JSON. */
    public String generateJson(String prompt) {
        return call(Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("responseMimeType", "application/json")));
    }

    public String generateJsonWithImage(String prompt, String base64Image, String mimeType) {
        return call(Map.of(
                "contents", List.of(Map.of("parts", List.of(
                        Map.of("text", prompt),
                        Map.of("inline_data", Map.of("mime_type", mimeType, "data", base64Image))))),
                "generationConfig", Map.of("responseMimeType", "application/json")));
    }

    private String call(Map<String, Object> body) {
        if (!configured) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI features are not set up on this server.");
        }
        JsonNode response = restClient.post()
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        // A blocked or empty answer has no text part
        String text = response == null ? ""
                : response.at("/candidates/0/content/parts/0/text").asText("").trim();
        if (text.isEmpty()) {
            log.warn("AI provider returned no text");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI service couldn't answer that. Please try again.");
        }
        return text;
    }
}
