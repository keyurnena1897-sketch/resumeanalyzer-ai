package com.prepline.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.prepline.dto.CareerNewsItemResponse;
import com.prepline.dto.CareerNewsResponse;
import com.prepline.model.entity.AppUser;
import com.prepline.model.entity.CareerNewsBrief;
import com.prepline.model.entity.Resume;
import com.prepline.repository.CareerNewsBriefRepository;
import com.prepline.repository.ResumeRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class CareerNewsService {
    private final ResumeRepository resumes;
    private final CareerNewsBriefRepository briefs;
    private final GNewsClient gnews;
    private final ObjectMapper objectMapper;

    public CareerNewsService(ResumeRepository resumes, CareerNewsBriefRepository briefs, GNewsClient gnews, ObjectMapper objectMapper) {
        this.resumes = resumes; this.briefs = briefs; this.gnews = gnews; this.objectMapper = objectMapper;
    }

    public CareerNewsResponse news(AppUser user, Long resumeId) { return load(user, resumeId, false); }
    public CareerNewsResponse refreshToday(AppUser user, Long resumeId) { return load(user, resumeId, true); }

    private CareerNewsResponse load(AppUser user, Long resumeId, boolean forceRefresh) {
        Resume resume = resumes.findByIdAndUserId(resumeId, user.getId()).orElseThrow(() -> new NoSuchElementException("Resume not found."));
        String role = resolvedRole(resume);
        if (role.isBlank()) return new CareerNewsResponse(resumeId, "PROFILE_PENDING", "", "Your resume career profile is still being prepared. Please refresh after analysis completes.", Instant.now(), List.of());

        // Persisted cache survives browser refreshes and Spring Boot restarts. It also prevents free-tier GNews burst limits.
        List<CareerNewsBrief> fresh = briefs.findByResumeIdAndFetchedAtAfterOrderByFetchedAtDesc(resumeId, Instant.now().minus(6, ChronoUnit.HOURS));
        if (!forceRefresh && !fresh.isEmpty()) return response(resumeId, role, "CACHED", "Saved role-relevant current-affairs briefs are ready.", fresh);
        List<CareerNewsBrief> previous = briefs.findTop6ByResumeIdOrderByFetchedAtDesc(resumeId);
        if (!gnews.isConfigured()) {
            if (!previous.isEmpty()) return response(resumeId, role, "CACHED", "Showing previously saved news briefs. Add GNEWS_API_KEY to refresh them.", previous);
            return new CareerNewsResponse(resumeId, "CONFIGURATION_REQUIRED", role, "Add GNEWS_API_KEY to receive current role-relevant news briefs.", Instant.now(), List.of());
        }

        List<CareerNewsItemResponse> items = List.of();
        for (String query : newsQueries(resume, role)) {
            items = distinct(gnews.search(query).stream().map(this::brief).toList());
            if (!items.isEmpty() || !gnews.lastError().isBlank()) break;
        }
        if (items.isEmpty()) {
            String error = gnews.lastError();
            if (!error.isBlank() && !previous.isEmpty()) return response(resumeId, role, "CACHED", error + " Showing previously saved briefs.", previous);
            if (!forceRefresh && !previous.isEmpty()) return response(resumeId, role, "CACHED", "Showing saved briefs because no new articles were returned.", previous);
            return new CareerNewsResponse(resumeId, error.isBlank() ? "NO_NEWS" : "UNAVAILABLE", role,
                    error.isBlank() ? "No role-related news is available today for " + role + ". Please try Generate Today's News later." : error, Instant.now(), List.of());
        }
        List<CareerNewsBrief> old = briefs.findByResumeId(resumeId);
        if (!old.isEmpty()) briefs.deleteAll(old);
        List<CareerNewsBrief> saved = items.stream().map(item -> persist(resume, item)).toList();
        briefs.saveAll(saved);
        return new CareerNewsResponse(resumeId, "READY", role, "Current affairs selected for your resume profile; read the highlights and revise the concepts.", Instant.now(), items);
    }

    /**
     * GNews performs better with a concise industry query than a long resume sentence. Every query
     * here is derived from the resume's role, industry, or domain evidence—never a generic headline feed.
     */
    private List<String> newsQueries(Resume resume, String role) {
        LinkedHashSet<String> queries = new LinkedHashSet<>();
        String domain = domainHint(resume.getRawText());
        String industry = clean(resume.getJobSearchIndustry());
        if (!domain.isBlank()) queries.add(query(domain + " industry news"));
        if (!industry.isBlank() && !industry.toLowerCase(Locale.ROOT).contains("resume derived")) {
            String primaryIndustryWord = industry.split(" ")[0];
            queries.add(query(primaryIndustryWord + " industry news"));
        }
        queries.add(query(role + " news"));
        queries.add(query(role + " industry update"));
        return queries.stream().filter(q -> !q.isBlank()).limit(4).toList();
    }

    private String domainHint(String text) {
        String source = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (source.contains("pharma") || source.contains("pharmaceutical") || source.contains("bulk drugs")) return "pharmaceutical";
        if (source.contains("clinical") || source.contains("laboratory") || source.contains("hospital")) return "healthcare";
        if (source.contains("bank") || source.contains("finance") || source.contains("accounting")) return "financial services";
        if (source.contains("manufacturing") || source.contains("plant production") || source.contains("production")) return "manufacturing";
        if (source.contains("software") || source.contains("programming") || source.contains("java") || source.contains("python")) return "technology";
        if (source.contains("education") || source.contains("teacher") || source.contains("training")) return "education";
        return "";
    }

    private String query(String value) {
        String clean = value.replaceAll("[^A-Za-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
        return clean.length() > 180 ? clean.substring(0, 180) : clean;
    }

    private String clean(String value) { return value == null ? "" : value.replaceAll("[^A-Za-z0-9 ]", " ").replaceAll("\\s+", " ").trim(); }

    private CareerNewsBrief persist(Resume resume, CareerNewsItemResponse item) {
        CareerNewsBrief brief = new CareerNewsBrief();
        brief.setResume(resume); brief.setHeadline(item.headline()); brief.setSummary(item.summary());
        try { brief.setHighlightsJson(objectMapper.writeValueAsString(item.highlights())); }
        catch (JsonProcessingException ex) { brief.setHighlightsJson("[]"); }
        brief.setSourceName(item.sourceName()); brief.setPublishedAt(item.publishedAt()); return brief;
    }

    private CareerNewsResponse response(Long resumeId, String role, String status, String message, List<CareerNewsBrief> stored) {
        List<CareerNewsItemResponse> items = distinct(stored.stream().map(brief -> new CareerNewsItemResponse(brief.getHeadline(), brief.getSummary(), highlights(brief.getHighlightsJson()), brief.getSourceName(), brief.getPublishedAt())).toList());
        return new CareerNewsResponse(resumeId, status, role, message, Instant.now(), items);
    }

    private List<CareerNewsItemResponse> distinct(List<CareerNewsItemResponse> items) {
        LinkedHashMap<String, CareerNewsItemResponse> unique = new LinkedHashMap<>();
        for (CareerNewsItemResponse item : items) {
            String key = item.headline().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
            unique.putIfAbsent(key, item);
        }
        return unique.values().stream().limit(3).toList();
    }

    private List<String> highlights(String json) {
        try { return List.copyOf(Arrays.asList(objectMapper.readValue(json == null ? "[]" : json, String[].class))); }
        catch (Exception ignored) { return List.of(); }
    }

    /** Uses an explicit designation as a safe fallback while the AI profile is unavailable. */
    private String resolvedRole(Resume resume) {
        if (resume.getJobSearchRole() != null && !resume.getJobSearchRole().isBlank()) return resume.getJobSearchRole().trim();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(?im)\\b(?:designation|job\\s*title|position|role)\\s*[:\\-]\\s*([A-Za-z][A-Za-z&/ .\\-]{2,80})").matcher(resume.getRawText());
        String role = "";
        while (matcher.find()) {
            String candidate = matcher.group(1).replaceAll("\\s+(duration|working\\s+area|company)\\b.*", "").trim();
            if (!candidate.isBlank()) role = candidate;
        }
        return role;
    }

    private CareerNewsItemResponse brief(GNewsClient.Article article) {
        String raw = article.description().isBlank() ? article.title() : article.description();
        String[] sentences = raw.split("(?<=[.!?])\\s+");
        String summary = sentences.length > 1 ? sentences[0] + " " + sentences[1] : raw;
        if (summary.length() > 360) summary = summary.substring(0, 357).trim() + "...";
        List<String> highlights = new ArrayList<>();
        if (sentences.length > 0) highlights.add(sentences[0]);
        if (sentences.length > 1 && !sentences[1].equals(sentences[0])) highlights.add(sentences[1]);
        return new CareerNewsItemResponse(article.title(), summary, List.copyOf(highlights), article.source(), article.publishedAt());
    }

}
