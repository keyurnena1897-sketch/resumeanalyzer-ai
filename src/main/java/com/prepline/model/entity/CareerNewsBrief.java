package com.prepline.model.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "career_news_briefs", indexes = @Index(name = "idx_news_resume_fetched", columnList = "resume_id,fetched_at"))
public class CareerNewsBrief {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "resume_id", nullable = false) private Resume resume;
    @Column(nullable = false, length = 300) private String headline;
    @Lob @Column(nullable = false, columnDefinition = "TEXT") private String summary;
    @Lob @Column(columnDefinition = "TEXT") private String highlightsJson;
    @Column(length = 150) private String sourceName;
    private Instant publishedAt;
    @Column(nullable = false) private Instant fetchedAt = Instant.now();
    public CareerNewsBrief() {}
    public Long getId(){return id;} public Resume getResume(){return resume;} public void setResume(Resume resume){this.resume=resume;}
    public String getHeadline(){return headline;} public void setHeadline(String headline){this.headline=headline;} public String getSummary(){return summary;} public void setSummary(String summary){this.summary=summary;}
    public String getHighlightsJson(){return highlightsJson;} public void setHighlightsJson(String highlightsJson){this.highlightsJson=highlightsJson;} public String getSourceName(){return sourceName;} public void setSourceName(String sourceName){this.sourceName=sourceName;}
    public Instant getPublishedAt(){return publishedAt;} public void setPublishedAt(Instant publishedAt){this.publishedAt=publishedAt;} public Instant getFetchedAt(){return fetchedAt;} public void setFetchedAt(Instant fetchedAt){this.fetchedAt=fetchedAt;}
}
