package com.prepline.dto;

import java.time.Instant;
import java.util.List;

public record JobRecommendationsResponse(Long resumeId, String status, String location,
                                         String matchedRole, String industry, List<String> analyzedSkills,
                                         String message, Instant searchedAt,
                                         List<JobRecommendationResponse> jobs,
                                         List<PortalSearchResponse> portalSearches) { }
