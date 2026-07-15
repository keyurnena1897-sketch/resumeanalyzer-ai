package com.prepline.dto;
import java.time.Instant; import java.time.LocalDate;
public record JobApplicationResponse(Long id,String title,String company,String location,String sourceUrl,String status,String notes,LocalDate followUpDate,Instant updatedAt) {}
