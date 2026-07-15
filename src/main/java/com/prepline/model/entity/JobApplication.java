package com.prepline.model.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "job_applications", indexes = @Index(name = "idx_application_user_updated", columnList = "user_id,updated_at"))
public class JobApplication {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private AppUser user;
    @Column(nullable = false, length = 300) private String title;
    @Column(nullable = false, length = 300) private String company;
    @Column(length = 250) private String location;
    @Column(length = 2048) private String sourceUrl;
    @Column(nullable = false, length = 30) private String status = "SAVED";
    @Lob @Column(columnDefinition = "TEXT") private String notes;
    private LocalDate followUpDate;
    @Column(nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();
    @PreUpdate void touch() { updatedAt = Instant.now(); }
    public JobApplication() {}
    public Long getId(){return id;} public AppUser getUser(){return user;} public void setUser(AppUser user){this.user=user;}
    public String getTitle(){return title;} public void setTitle(String title){this.title=title;} public String getCompany(){return company;} public void setCompany(String company){this.company=company;}
    public String getLocation(){return location;} public void setLocation(String location){this.location=location;} public String getSourceUrl(){return sourceUrl;} public void setSourceUrl(String sourceUrl){this.sourceUrl=sourceUrl;}
    public String getStatus(){return status;} public void setStatus(String status){this.status=status;} public String getNotes(){return notes;} public void setNotes(String notes){this.notes=notes;}
    public LocalDate getFollowUpDate(){return followUpDate;} public void setFollowUpDate(LocalDate followUpDate){this.followUpDate=followUpDate;} public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
