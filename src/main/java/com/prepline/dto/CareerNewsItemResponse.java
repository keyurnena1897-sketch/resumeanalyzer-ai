package com.prepline.dto;

import java.time.Instant;
import java.util.List;

/** No article link is exposed: news is presented as a concise in-app learning brief. */
public record CareerNewsItemResponse(String headline, String summary, List<String> highlights,
                                    String sourceName, Instant publishedAt) { }
