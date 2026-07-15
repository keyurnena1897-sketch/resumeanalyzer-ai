package com.prepline.dto;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
public record UpdateApplicationRequest(@Pattern(regexp="SAVED|APPLIED|INTERVIEW|OFFER|REJECTED") String status,
 @Size(max=5000) String notes, LocalDate followUpDate) {}
