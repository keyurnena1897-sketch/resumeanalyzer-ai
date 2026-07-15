package com.prepline.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** Cohere v2 structured-output client used for resume reasoning, MCQs, and rewrite generation. */
@Service
public class CohereClient {
    private static final Logger log = LoggerFactory.getLogger(CohereClient.class);
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final String chatUrl;
    private final AtomicLong pausedUntil = new AtomicLong(0);

    public CohereClient(RestTemplate restTemplate, ObjectMapper objectMapper,
                        @Value("${cohere.api.key:}") String apiKey,
                        @Value("${cohere.api.model:command-a-03-2025}") String model,
                        @Value("${cohere.api.chat-url:https://api.cohere.com/v2/chat}") String chatUrl) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.chatUrl = chatUrl;
    }

    public Optional<JsonNode> generateJson(String prompt) {
        if (!isConfigured() || System.currentTimeMillis() < pausedUntil.get()) return Optional.empty();
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0,
                "response_format", Map.of("type", "json_object")
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        try {
            String response = restTemplate.postForObject(chatUrl, new HttpEntity<>(body, headers), String.class);
            JsonNode root = objectMapper.readTree(response);
            JsonNode text = root.path("message").path("content").path(0).path("text");
            if (!text.isTextual() || text.asText().isBlank()) return Optional.empty();
            return Optional.of(objectMapper.readTree(text.asText()));
        } catch (HttpClientErrorException.TooManyRequests ex) {
            pausedUntil.set(System.currentTimeMillis() + 60_000L);
            log.warn("Cohere returned HTTP 429. Pausing Cohere calls for 60 seconds.");
            return Optional.empty();
        } catch (RestClientException | JsonProcessingException ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage().replaceAll("[\\r\\n]+", " ");
            log.warn("Cohere JSON request failed ({}); caller will use fallback.", message.substring(0, Math.min(220, message.length())));
            return Optional.empty();
        }
    }

    public boolean isConfigured() { return StringUtils.hasText(apiKey) && !apiKey.startsWith("YOUR_"); }
    public boolean isRateLimited() { return System.currentTimeMillis() < pausedUntil.get(); }
}
