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

import java.util.ArrayList;
import java.util.List;

/** Live job-listing client. JSearch is the authoritative data source; Cohere never invents listings. */
@Service
public class JSearchClient {
    private static final Logger log = LoggerFactory.getLogger(JSearchClient.class);
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String host;
    private final String baseUrl;

    public JSearchClient(RestTemplate restTemplate, ObjectMapper objectMapper,
                         @Value("${jsearch.api.key:}") String apiKey,
                         @Value("${jsearch.api.host:jsearch.p.rapidapi.com}") String host,
                         @Value("${jsearch.api.base-url:https://jsearch.p.rapidapi.com/search}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.host = host;
        this.baseUrl = baseUrl;
    }

    public List<JobListing> search(String role, String location) {
        if (!isConfigured()) return List.of();
        String query = role + " jobs in " + location;
        String url = UriComponentsBuilder.fromUriString(baseUrl).queryParam("query", query)
                .queryParam("page", 1).queryParam("num_pages", 1).queryParam("country", "in")
                .queryParam("date_posted", "all").build().toUriString();
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-RapidAPI-Key", apiKey);
        headers.set("X-RapidAPI-Host", host);
        try {
            String response = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class).getBody();
            JsonNode data = objectMapper.readTree(response).path("data");
            if (!data.isArray()) return List.of();
            List<JobListing> results = new ArrayList<>();
            for (JsonNode item : data) {
                String title = text(item, "job_title");
                String company = text(item, "employer_name");
                String applyUrl = text(item, "job_apply_link");
                if (title.isBlank() || company.isBlank() || !(applyUrl.startsWith("https://") || applyUrl.startsWith("http://"))) continue;
                String place = String.join(", ", List.of(text(item, "job_city"), text(item, "job_state"), text(item, "job_country")).stream().filter(v -> !v.isBlank()).toList());
                String mode = item.path("job_is_remote").asBoolean(false) ? "Remote" : "On-site / Hybrid";
                String publisher = text(item, "job_publisher");
                String description = text(item, "job_description");
                results.add(new JobListing(title, company, place, mode, publisher.isBlank() ? "JSearch" : publisher, applyUrl, description));
                if (results.size() == 10) break;
            }
            return results;
        } catch (RestClientException | java.io.IOException ex) {
            log.warn("JSearch request failed; no live jobs will be shown: {}", ex.getMessage());
            return List.of();
        }
    }

    private String text(JsonNode node, String field) { return node.path(field).asText("").trim(); }
    public boolean isConfigured() { return StringUtils.hasText(apiKey) && !apiKey.startsWith("YOUR_"); }
    public record JobListing(String title, String company, String location, String workMode, String publisher, String applyUrl, String description) { }
}
