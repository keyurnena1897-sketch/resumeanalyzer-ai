package com.prepline.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ResumeAnalysisService {
    private static final List<String> KNOWN_SKILLS = List.of(
            "Java", "Spring Boot", "SQL", "MySQL", "REST API", "Docker", "Kubernetes", "AWS", "Git",
            "React", "JavaScript", "TypeScript", "Python", "CI/CD", "Microservices", "JPA", "Hibernate",
            "Agile", "Maven", "JWT", "HTML", "CSS", "Leadership", "Communication", "Machine Learning"
    );
    private static final Set<String> STOP_WORDS = Set.of("with", "that", "this", "from", "have", "will", "your", "their",
            "about", "into", "using", "team", "teams", "work", "role", "candidate", "years", "year", "experience",
            "skills", "ability", "strong", "including", "related", "other", "required", "preferred", "must", "should",
            "build", "develop", "support", "across", "ensure", "company", "position", "looking", "knowledge");
    private static final Pattern ACTION_VERBS = Pattern.compile("\\b(achieved|analyzed|architected|built|collaborated|created|delivered|designed|developed|engineered|implemented|improved|increased|launched|led|managed|optimized|owned|reduced|streamlined|tested)\\b", Pattern.CASE_INSENSITIVE);

    private final CohereClient cohereClient;

    public ResumeAnalysisService(CohereClient cohereClient) {
        this.cohereClient = cohereClient;
    }

    public AnalysisResult analyze(String rawText, String jobDescription) {
        String cleanText = normalize(rawText);
        String cleanJobDescription = normalize(jobDescription);
        List<String> keywords = extractKeywords(cleanJobDescription, cleanText);
        List<String> missing = keywords.stream().filter(keyword -> !containsPhrase(cleanText, keyword)).limit(12).toList();
        int keywordCoverage = keywords.isEmpty() ? 0 : (int) Math.round((keywords.size() - missing.size()) * 100.0 / keywords.size());
        int sectionCount = detectSectionCount(cleanText);
        int actionVerbCount = countActionVerbs(cleanText);
        int wordCount = cleanText.isBlank() ? 0 : cleanText.split("\\s+").length;

        int localScore = 38
                + Math.min(16, wordCount / 70)
                + Math.min(20, sectionCount * 4)
                + Math.min(10, actionVerbCount * 2)
                + (keywords.isEmpty() ? Math.min(9, countKnownSkills(cleanText)) : Math.min(20, keywordCoverage / 5))
                + (cleanText.matches("(?s).*\\b[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}\\b.*") ? 4 : 0);
        localScore = clamp(localScore, 25, 96);
        int localProbability = clamp((int) Math.round(localScore * 0.72 + keywordCoverage * 0.28), 20, 98);
        LinkedHashMap<String, String> suggestions = localSuggestions(cleanText, missing, sectionCount, actionVerbCount, wordCount);

        boolean cohereEnhanced = false;
        CareerProfile careerProfile = CareerProfile.empty();
        Optional<JsonNode> aiResult = cohereClient.generateJson(buildAnalysisPrompt(rawText, jobDescription));
        if (aiResult.isPresent()) {
            cohereEnhanced = true;
            JsonNode node = aiResult.get();
            Integer aiScore = validScore(node.path("atsScore"));
            Integer aiProbability = validScore(node.path("hiringProbability"));
            careerProfile = parseCareerProfile(node.path("careerProfile"));
            if (aiScore != null) localScore = aiScore;
            if (aiProbability != null) localProbability = aiProbability;
            List<String> aiMissing = strings(node.path("missingKeywords"), 12);
            if (!aiMissing.isEmpty()) missing = aiMissing;
            JsonNode aiSuggestions = node.path("suggestions");
            if (aiSuggestions.isObject()) {
                aiSuggestions.fields().forEachRemaining(entry -> {
                    String value = entry.getValue().asText("").trim();
                    if (!value.isBlank() && value.length() <= 1800) {
                        suggestions.put(titleCase(entry.getKey()), value);
                    }
                });
            }
        }
        return new AnalysisResult(localScore, localProbability, cohereEnhanced ? "COHERE" : "LOCAL", careerProfile,
                List.copyOf(missing), Collections.unmodifiableMap(suggestions), List.copyOf(keywords));
    }

    public List<String> extractKeywords(String jobDescription, String resumeText) {
        LinkedHashSet<String> found = new LinkedHashSet<>();
        String jd = normalize(jobDescription);
        if (StringUtils.hasText(jd)) {
            for (String skill : KNOWN_SKILLS) {
                if (containsPhrase(jd, skill)) found.add(skill);
            }
            Matcher matcher = Pattern.compile("\\b[A-Za-z][A-Za-z+#.-]{3,}\\b").matcher(jd);
            while (matcher.find() && found.size() < 28) {
                String candidate = matcher.group().trim();
                String lower = candidate.toLowerCase(Locale.ROOT);
                if (candidate.length() <= 28 && !STOP_WORDS.contains(lower) && !lower.matches(".*\\d.*")) {
                    found.add(candidate);
                }
            }
        }
        if (found.isEmpty()) {
            for (String skill : KNOWN_SKILLS) {
                if (containsPhrase(normalize(resumeText), skill)) found.add(skill);
            }
        }
        return found.stream().limit(24).toList();
    }

    private LinkedHashMap<String, String> localSuggestions(String text, List<String> missing, int sectionCount,
                                                             int actionVerbCount, int wordCount) {
        LinkedHashMap<String, String> suggestions = new LinkedHashMap<>();
        suggestions.put("Summary", wordCount < 180
                ? "Add a focused 2–3 line professional summary stating your target role, strongest domain skills, and one measurable achievement."
                : "Open with a concise role-targeted summary that repeats the most relevant job language without using a generic objective.");
        suggestions.put("Experience", actionVerbCount < 4
                ? "Rewrite experience bullets with decisive action verbs such as Developed, Improved, Led, or Optimized, then quantify scope, time, cost, or quality impact."
                : "Keep each experience bullet outcome-led: pair a strong action verb with a measurable result and the technology or business context.");
        suggestions.put("Skills", missing.isEmpty()
                ? "Your listed skills align well. Group technical tools by category and make sure every skill can be supported by a project or experience bullet."
                : "Address relevant gaps where truthful: add evidence for " + String.join(", ", missing.stream().limit(6).toList()) + ", using the job description's exact terminology.");
        suggestions.put("Formatting", sectionCount < 3
                ? "Use clear ATS-recognizable headings: Summary, Experience, Skills, Education, and Projects. Avoid tables, columns, graphics, headers, and text boxes."
                : "Use a single-column, text-first layout with consistent dates and bullet indentation. Keep contact details and section headings easy for ATS parsers to read.");
        suggestions.put("Resume Upgrade", "Download the PrepLine optimized PDF for a polished, ATS-safe single-column version. Review every fact before sending it to an employer.");
        return suggestions;
    }

    private String buildAnalysisPrompt(String resume, String jobDescription) {
        String safeResume = trimForPrompt(resume, 12000);
        String safeJob = trimForPrompt(jobDescription, 7000);
        return "You are an ATS resume analyst and career profiler. Return ONLY a valid JSON object with exactly these keys: "
                + "atsScore (integer 0-100), hiringProbability (integer 0-100), missingKeywords (array of up to 12 concise strings), "
                + "suggestions (object with Summary, Experience, Skills, Formatting string values), "
                + "careerProfile (object with primaryRole string, industry string, skills array max 12, confidence integer 0-100), "
                + "Infer careerProfile only from demonstrated roles and work evidence. Do not mistake chemistry/pharma reactions for the React framework or invent a technology profession. "
                + "Use constructive, truthful advice and do not invent candidate achievements.\nRESUME:\n" + safeResume
                + "\nTARGET JOB DESCRIPTION:\n" + safeJob;
    }

    private int detectSectionCount(String text) {
        int sections = 0;
        String padded = " " + text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ") + " ";
        for (String heading : List.of("summary", "profile", "experience", "employment", "education", "skills", "projects", "certifications")) {
            if (padded.contains(" " + heading + " ")) sections++;
        }
        return Math.min(sections, 5);
    }

    private int countActionVerbs(String text) {
        Matcher matcher = ACTION_VERBS.matcher(text);
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }

    private int countKnownSkills(String text) {
        return (int) KNOWN_SKILLS.stream().filter(skill -> containsPhrase(text, skill)).count();
    }

    private List<String> strings(JsonNode node, int max) {
        if (!node.isArray()) return List.of();
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (JsonNode value : node) {
            String text = value.asText("").trim();
            if (!text.isBlank() && text.length() <= 120) values.add(text);
            if (values.size() == max) break;
        }
        return List.copyOf(values);
    }

    private Integer validScore(JsonNode node) {
        if (!node.canConvertToInt()) return null;
        int value = node.asInt();
        return value >= 0 && value <= 100 ? value : null;
    }

    private CareerProfile parseCareerProfile(JsonNode node) {
        if (!node.isObject()) return CareerProfile.empty();
        String role = node.path("primaryRole").asText("").trim();
        String industry = node.path("industry").asText("").trim();
        int confidence = node.hasNonNull("confidence") ? node.path("confidence").asInt(role.isBlank() ? 0 : 75)
                : (role.isBlank() ? 0 : 75);
        List<String> skills = strings(node.path("skills"), 12);
        return new CareerProfile(role.length() > 250 ? role.substring(0, 250) : role,
                industry.length() > 250 ? industry.substring(0, 250) : industry, skills, confidence);
    }

    private boolean containsPhrase(String source, String phrase) {
        String normalizedSource = " " + normalize(source).replaceAll("[^a-z0-9+#/.]+", " ") + " ";
        String normalizedPhrase = " " + normalize(phrase).replaceAll("[^a-z0-9+#/.]+", " ") + " ";
        return normalizedSource.contains(normalizedPhrase);
    }

    private String normalize(String value) { return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim(); }
    private String trimForPrompt(String value, int limit) { String safe = value == null ? "" : value.trim(); return safe.length() > limit ? safe.substring(0, limit) : safe; }
    private int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
    private String titleCase(String value) { return value == null || value.isBlank() ? "Advice" : Character.toUpperCase(value.charAt(0)) + value.substring(1); }

    public record AnalysisResult(int atsScore, int hiringProbability, String analysisProvider, CareerProfile careerProfile,
                                 List<String> missingKeywords,
                                 Map<String, String> suggestions, List<String> analyzedKeywords) { }
    public record CareerProfile(String primaryRole, String industry, List<String> skills, int confidence) {
        static CareerProfile empty() { return new CareerProfile("", "", List.of(), 0); }
        public boolean isUsable() { return primaryRole != null && !primaryRole.isBlank() && confidence >= 50; }
    }
}
