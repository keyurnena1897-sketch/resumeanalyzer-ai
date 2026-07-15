package com.prepline.dto;

import java.time.Instant;

public record ResumeCardResponse(Long id, String originalFilename, Integer atsScore,
                                 Integer hiringProbability, Instant uploadedAt) { }
