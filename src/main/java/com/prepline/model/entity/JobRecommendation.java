package com.prepline.model.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** A live, grounded job result associated with the resume that triggered the search. */
@Entity
@Table(name = "job_recommendations", indexes = {
        @Index(name = "idx_job_recommendation_resume_score", columnList = "resume_id,match_score")
})
public class JobRecommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resume_id", nullable = false)
    private Resume resume;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(nullable = false, length = 300)
    private String company;

    @Column(length = 250)
    private String location;

    @Column(length = 80)
    private String workMode;

    @Column(nullable = false)
    private Integer matchScore;

    @Column(length = 600)
    private String matchReason;

    @Column(nullable = false, length = 300)
    private String sourceName;

    @Column(nullable = false, length = 2048)
    private String sourceUrl;

    @Column(nullable = false, updatable = false)
    private Instant foundAt = Instant.now();

    public JobRecommendation() { }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public void setUser(AppUser user) { this.user = user; }
    public Resume getResume() { return resume; }
    public void setResume(Resume resume) { this.resume = resume; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getWorkMode() { return workMode; }
    public void setWorkMode(String workMode) { this.workMode = workMode; }
    public Integer getMatchScore() { return matchScore; }
    public void setMatchScore(Integer matchScore) { this.matchScore = matchScore; }
    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Instant getFoundAt() { return foundAt; }
    public void setFoundAt(Instant foundAt) { this.foundAt = foundAt; }
}
