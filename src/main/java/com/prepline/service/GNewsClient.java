package com.prepline.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** GNews is used only to retrieve current articles; summaries remain in-app and links are not exposed. */
@Service
public class GNewsClient {
    private static final Logger log = LoggerFactory.getLogger(GNewsClient.class);
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String baseUrl;
    private volatile String lastError = "";

    public GNewsClient(RestTemplate restTemplate, ObjectMapper objectMapper,
                       @Value("${gnews.api.key:}") String apiKey,
                       @Value("${gnews.api.base-url:https://gnews.io/api/v4/search}") String baseUrl) {
        this.restTemplate = restTemplate; this.objectMapper = objectMapper; this.apiKey = apiKey == null ? "" : apiKey.trim(); this.baseUrl = baseUrl;
    }
    public List<Article> search(String query) {
        if (!isConfigured()) return List.of();
        String url = UriComponentsBuilder.fromUriString(baseUrl).queryParam("q", query).queryParam("lang", "en")
                .queryParam("max", 6).queryParam("sortby", "publishedAt").queryParam("token", apiKey).build().toUriString();
        try {
            String body = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(new HttpHeaders()), String.class).getBody();
            JsonNode articles = objectMapper.readTree(body).path("articles");
            if (!articles.isArray()) return List.of();
            List<Article> output = new ArrayList<>();
            for (JsonNode article : articles) {
                String title = clean(article.path("title").asText(""), 300);
                String description = clean(article.path("description").asText(""), 1000);
                String source = clean(article.path("source").path("name").asText(""), 150);
                Instant published = parse(article.path("publishedAt").asText(""));
                if (!title.isBlank()) output.add(new Article(title, description, source.isBlank() ? "Current affairs source" : source, published));
            }
            lastError = "";
            return output;
        } catch (RestClientException | java.io.IOException ex) { lastError = "GNews could not retrieve articles. Verify GNEWS_API_KEY, free-tier quota, and network access."; log.warn("GNews request failed: {}", ex.getMessage()); return List.of(); }
    }
    public boolean isConfigured() { return StringUtils.hasText(apiKey) && !apiKey.startsWith("YOUR_"); }
    public String lastError() { return lastError; }
    private String clean(String value,int limit){String v=value==null?"":value.replaceAll("\\s+"," ").trim();return v.length()>limit?v.substring(0,limit):v;}
    private Instant parse(String value){try{return Instant.parse(value);}catch(Exception ignored){return Instant.now();}}
    public record Article(String title,String description,String source,Instant publishedAt){}
}
