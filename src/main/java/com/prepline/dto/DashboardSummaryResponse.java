package com.prepline.dto;

import java.util.List;

/** Aggregated dashboard metrics for the authenticated candidate. */
public record DashboardSummaryResponse(
        long totalResumesUploaded,
        long historicalQuizCompletions,
        double averageAtsScore,
        double averageQuizScore,
        double averageHiringProbability,
        List<TrendMetric> trendingPerformance,
        List<ResumeCardResponse> recentResumes
) { }
