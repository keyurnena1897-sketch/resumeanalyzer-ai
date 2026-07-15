package com.prepline.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record SaveApplicationRequest(@NotBlank @Size(max=300) String title, @NotBlank @Size(max=300) String company,
 @Size(max=250) String location, @Size(max=2048) String sourceUrl) {}
