package com.prepline.repository;

import com.prepline.model.entity.JobRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobRecommendationRepository extends JpaRepository<JobRecommendation, Long> {
    List<JobRecommendation> findByResumeIdOrderByMatchScoreDescFoundAtDesc(Long resumeId);
    List<JobRecommendation> findByResumeId(Long resumeId);
}
