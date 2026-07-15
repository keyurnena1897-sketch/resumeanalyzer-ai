package com.prepline.dto;

import jakarta.validation.constraints.Size;

public record JobRefreshRequest(@Size(max = 250) String location) { }
