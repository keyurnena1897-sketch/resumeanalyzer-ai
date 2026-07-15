package com.prepline.dto;

import java.time.Instant;
import java.util.List;

public record CareerNewsResponse(Long resumeId, String status, String profileRole, String message,
                                 Instant generatedAt, List<CareerNewsItemResponse> news) { }
