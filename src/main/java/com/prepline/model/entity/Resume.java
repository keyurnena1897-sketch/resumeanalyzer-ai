package com.prepline.model.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "resumes", indexes = {
        @Index(name = "idx_resume_user_created", columnList = "user_id,created_at")
})
public class Resume {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String rawText;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String jobDescription;

    @Column(nullable = false)
    private Integer atsScore;

    @Column(nullable = false)
    private Integer hiringProbability;

    @Column(length = 20)
    private String analysisProvider = "LOCAL";

    @Column(nullable = false, length = 20)
    private String jobSearchStatus = "PENDING";

    @Column(length = 250)
    private String jobSearchLocation;

    @Column(length = 600)
    private String jobSearchMessage;

    @Column(length = 250)
    private String jobSearchRole;

    @Column(length = 250)
    private String jobSearchIndustry;

    @Column(length = 1000)
    private String jobSearchKeywords;

    @Column
    private Instant jobSearchUpdatedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "resume_missing_keywords", joinColumns = @JoinColumn(name = "resume_id"))
    @Column(name = "keyword", nullable = false, length = 160)
    @OrderColumn(name = "keyword_order")
    private List<String> missingKeywords = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "resume_suggestions", joinColumns = @JoinColumn(name = "resume_id"))
    @MapKeyColumn(name = "section_name", length = 80)
    @Column(name = "suggestion_text", nullable = false, length = 2000)
    private Map<String, String> suggestions = new LinkedHashMap<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void markUpdated() { updatedAt = Instant.now(); }

    public Resume() { }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public void setUser(AppUser user) { this.user = user; }
    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getRawText() { return rawText; }
    public void setRawText(String rawText) { this.rawText = rawText; }
    public String getJobDescription() { return jobDescription; }
    public void setJobDescription(String jobDescription) { this.jobDescription = jobDescription; }
    public Integer getAtsScore() { return atsScore; }
    public void setAtsScore(Integer atsScore) { this.atsScore = atsScore; }
    public Integer getHiringProbability() { return hiringProbability; }
    public void setHiringProbability(Integer hiringProbability) { this.hiringProbability = hiringProbability; }
    public String getAnalysisProvider() { return analysisProvider == null ? "LOCAL" : analysisProvider; }
    public void setAnalysisProvider(String analysisProvider) { this.analysisProvider = analysisProvider; }
    public String getJobSearchStatus() { return jobSearchStatus; }
    public void setJobSearchStatus(String jobSearchStatus) { this.jobSearchStatus = jobSearchStatus; }
    public String getJobSearchLocation() { return jobSearchLocation; }
    public void setJobSearchLocation(String jobSearchLocation) { this.jobSearchLocation = jobSearchLocation; }
    public String getJobSearchMessage() { return jobSearchMessage; }
    public void setJobSearchMessage(String jobSearchMessage) { this.jobSearchMessage = jobSearchMessage; }
    public String getJobSearchRole() { return jobSearchRole; }
    public void setJobSearchRole(String jobSearchRole) { this.jobSearchRole = jobSearchRole; }
    public String getJobSearchIndustry() { return jobSearchIndustry; }
    public void setJobSearchIndustry(String jobSearchIndustry) { this.jobSearchIndustry = jobSearchIndustry; }
    public String getJobSearchKeywords() { return jobSearchKeywords; }
    public void setJobSearchKeywords(String jobSearchKeywords) { this.jobSearchKeywords = jobSearchKeywords; }
    public Instant getJobSearchUpdatedAt() { return jobSearchUpdatedAt; }
    public void setJobSearchUpdatedAt(Instant jobSearchUpdatedAt) { this.jobSearchUpdatedAt = jobSearchUpdatedAt; }
    public List<String> getMissingKeywords() { return missingKeywords; }
    public void setMissingKeywords(List<String> missingKeywords) { this.missingKeywords = new ArrayList<>(missingKeywords); }
    public Map<String, String> getSuggestions() { return suggestions; }
    public void setSuggestions(Map<String, String> suggestions) { this.suggestions = new LinkedHashMap<>(suggestions); }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
