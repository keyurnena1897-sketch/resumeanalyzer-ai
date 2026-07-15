package com.prepline.controller;

import com.prepline.dto.JobRecommendationsResponse;
import com.prepline.dto.JobRefreshRequest;
import com.prepline.model.entity.AppUser;
import com.prepline.repository.AppUserRepository;
import com.prepline.service.JobRecommendationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/jobs")
public class JobRecommendationController {
    private final JobRecommendationService jobRecommendationService;
    private final AppUserRepository userRepository;

    public JobRecommendationController(JobRecommendationService jobRecommendationService, AppUserRepository userRepository) {
        this.jobRecommendationService = jobRecommendationService;
        this.userRepository = userRepository;
    }

    @GetMapping("/resumes/{resumeId}")
    public JobRecommendationsResponse jobs(@AuthenticationPrincipal UserDetails principal, @PathVariable Long resumeId) {
        return jobRecommendationService.get(currentUser(principal), resumeId);
    }

    @PostMapping("/resumes/{resumeId}/refresh")
    public JobRecommendationsResponse refresh(@AuthenticationPrincipal UserDetails principal, @PathVariable Long resumeId,
                                              @Valid @RequestBody(required = false) JobRefreshRequest request) {
        return jobRecommendationService.refresh(currentUser(principal), resumeId, request == null ? "" : request.location());
    }

    private AppUser currentUser(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new java.util.NoSuchElementException("Account not found."));
    }
}
