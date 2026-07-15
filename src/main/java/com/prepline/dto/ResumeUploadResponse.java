package com.prepline.dto;

import java.util.List;
import java.util.Map;

/** Structural resume analysis contract used by the asynchronous upload UI. */
public record ResumeUploadResponse(
        Long resumeId,
        String originalFilename,
        List<String> resumeTextArray,
        int atsScore,
        int hiringProbability,
        String analysisProvider,
        String jobSearchStatus,
        String jobSearchLocation,
        String careerRole,
        String careerIndustry,
        List<String> missingKeywords,
        Map<String, String> improvementSuggestions
) { }
