package com.prepline.controller;

import com.prepline.dto.*;
import com.prepline.model.entity.AppUser;
import com.prepline.repository.AppUserRepository;
import com.prepline.service.ResumeService;
import com.prepline.service.ResumeUpgradeService;
import com.prepline.service.InterviewRevisionService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {
    private final ResumeService resumeService;
    private final ResumeUpgradeService resumeUpgradeService;
    private final InterviewRevisionService interviewRevisionService;
    private final AppUserRepository userRepository;

    public ResumeController(ResumeService resumeService, ResumeUpgradeService resumeUpgradeService, InterviewRevisionService interviewRevisionService, AppUserRepository userRepository) {
        this.resumeService = resumeService;
        this.resumeUpgradeService = resumeUpgradeService;
        this.interviewRevisionService = interviewRevisionService;
        this.userRepository = userRepository;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeUploadResponse upload(@AuthenticationPrincipal UserDetails principal,
                                       @RequestPart("resume") MultipartFile resume,
                                       @RequestParam(value = "jobLocation", required = false, defaultValue = "") String jobLocation) {
        return resumeService.upload(currentUser(principal), resume, jobLocation);
    }

    @GetMapping
    public List<ResumeCardResponse> list(@AuthenticationPrincipal UserDetails principal) {
        return resumeService.list(currentUser(principal));
    }

    @GetMapping("/{resumeId}")
    public ResumeUploadResponse getOne(@AuthenticationPrincipal UserDetails principal, @PathVariable Long resumeId) {
        return resumeService.getOne(currentUser(principal), resumeId);
    }

    @GetMapping("/{resumeId}/upgrade/download")
    public ResponseEntity<byte[]> downloadUpgrade(@AuthenticationPrincipal UserDetails principal, @PathVariable Long resumeId) {
        ResumeUpgradeService.UpgradedResumeFile file = resumeUpgradeService.generate(currentUser(principal), resumeId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.content());
    }

    @GetMapping("/{resumeId}/interview-revision/download")
    public ResponseEntity<byte[]> downloadInterviewRevision(@AuthenticationPrincipal UserDetails principal, @PathVariable Long resumeId) {
        InterviewRevisionService.RevisionFile file = interviewRevisionService.generate(currentUser(principal), resumeId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.content());
    }

    @DeleteMapping("/{resumeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserDetails principal, @PathVariable Long resumeId) {
        resumeService.delete(currentUser(principal), resumeId);
    }

    private AppUser currentUser(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new java.util.NoSuchElementException("Account not found."));
    }
}
