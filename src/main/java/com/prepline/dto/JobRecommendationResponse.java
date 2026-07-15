package com.prepline.dto;

import java.time.Instant;

/** A verifiable, currently retrieved job source. */
public record JobRecommendationResponse(Long id, String title, String company, String location,
                                        String workMode, int matchScore, String matchReason,
                                        String sourceName, String sourceUrl, Instant foundAt) { }
