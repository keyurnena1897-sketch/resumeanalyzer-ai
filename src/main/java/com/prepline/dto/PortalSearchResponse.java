package com.prepline.dto;

/** A direct, pre-filled live search on a recognised job portal. */
public record PortalSearchResponse(String portal, String roleQuery, String location,
                                   String searchUrl, String actionLabel) { }
