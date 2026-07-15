package com.prepline.service;

import com.prepline.dto.*;
import com.prepline.model.entity.AppUser;
import com.prepline.model.entity.Resume;
import com.prepline.repository.CareerNewsBriefRepository;
import com.prepline.repository.JobRecommendationRepository;
import com.prepline.repository.QuizAttemptRepository;
import com.prepline.repository.QuizQuestionRepository;
import com.prepline.repository.ResumeRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
public class ResumeService {
    private final ResumeRepository resumeRepository;
    private final CareerNewsBriefRepository newsBriefRepository;
    private final JobRecommendationRepository jobRecommendationRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final ResumeTextExtractor textExtractor;
    private final ResumeAnalysisService analysisService;
    private final JobRecommendationService jobRecommendationService;

    public ResumeService(ResumeRepository resumeRepository,
                         CareerNewsBriefRepository newsBriefRepository,
                         JobRecommendationRepository jobRecommendationRepository,
                         QuizQuestionRepository quizQuestionRepository,
                         QuizAttemptRepository quizAttemptRepository,
                         ResumeTextExtractor textExtractor,
                         ResumeAnalysisService analysisService,
                         JobRecommendationService jobRecommendationService) {
        this.resumeRepository = resumeRepository;
        this.newsBriefRepository = newsBriefRepository;
        this.jobRecommendationRepository = jobRecommendationRepository;
        this.quizQuestionRepository = quizQuestionRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.textExtractor = textExtractor;
        this.analysisService = analysisService;
        this.jobRecommendationService = jobRecommendationService;
    }

    @Transactional
    public ResumeUploadResponse upload(AppUser user, MultipartFile file, String jobLocation) {
        String rawText = textExtractor.extract(file);
        ResumeAnalysisService.AnalysisResult analysis = analysisService.analyze(rawText, "");
        Resume resume = new Resume();
        resume.setUser(user);
        resume.setOriginalFilename(safeFilename(file.getOriginalFilename()));
        resume.setContentType(StringUtils.hasText(file.getContentType()) ? file.getContentType() : "application/octet-stream");
        resume.setRawText(rawText);
        resume.setJobDescription("");
        resume.setAtsScore(analysis.atsScore());
        resume.setHiringProbability(analysis.hiringProbability());
        resume.setAnalysisProvider(analysis.analysisProvider());
        if (analysis.careerProfile().isUsable()) {
            resume.setJobSearchRole(analysis.careerProfile().primaryRole());
            resume.setJobSearchIndustry(analysis.careerProfile().industry());
            resume.setJobSearchKeywords(String.join("|", analysis.careerProfile().skills()));
        }
        resume.setJobSearchLocation(jobLocation == null ? "" : jobLocation.trim());
        resume.setMissingKeywords(analysis.missingKeywords());
        resume.setSuggestions(analysis.suggestions());
        Resume saved = resumeRepository.save(resume);
        jobRecommendationService.queueInitialSearch(saved);
        return toUploadResponse(saved);
    }

    @Transactional
    public void delete(AppUser user, Long resumeId) {
        Resume resume = findOwned(user, resumeId);
        List<com.prepline.model.entity.JobRecommendation> jobRecommendations = jobRecommendationRepository.findByResumeId(resumeId);
        if (!jobRecommendations.isEmpty()) jobRecommendationRepository.deleteAll(jobRecommendations);
        List<com.prepline.model.entity.CareerNewsBrief> briefs = newsBriefRepository.findByResumeId(resumeId);
        if (!briefs.isEmpty()) newsBriefRepository.deleteAll(briefs);
        var attempts = quizAttemptRepository.findByResumeId(resumeId);
        if (!attempts.isEmpty()) quizAttemptRepository.deleteAll(attempts);
        var questions = quizQuestionRepository.findByResumeId(resumeId);
        if (!questions.isEmpty()) quizQuestionRepository.deleteAll(questions);
        resumeRepository.delete(resume);
    }

    @Transactional
    public ResumeUploadResponse getOne(AppUser user, Long resumeId) {
        return toUploadResponse(findOwned(user, resumeId));
    }

    @Transactional
    public List<ResumeCardResponse> list(AppUser user) {
        return resumeRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(resume -> new ResumeCardResponse(resume.getId(), resume.getOriginalFilename(), resume.getAtsScore(),
                        resume.getHiringProbability(), resume.getCreatedAt()))
                .toList();
    }

    public Resume findOwned(AppUser user, Long resumeId) {
        return resumeRepository.findByIdAndUserId(resumeId, user.getId())
                .orElseThrow(() -> new java.util.NoSuchElementException("Resume not found."));
    }

    private ResumeUploadResponse toUploadResponse(Resume resume) {
        List<String> lines = new ArrayList<>();
        for (String line : resume.getRawText().split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isBlank()) lines.add(trimmed);
            if (lines.size() == 120) break;
        }
        return new ResumeUploadResponse(resume.getId(), resume.getOriginalFilename(), List.copyOf(lines),
                resume.getAtsScore(), resume.getHiringProbability(), resume.getAnalysisProvider(), resume.getJobSearchStatus(), resume.getJobSearchLocation(),
                resume.getJobSearchRole(), resume.getJobSearchIndustry(),
                List.copyOf(resume.getMissingKeywords()), java.util.Map.copyOf(resume.getSuggestions()));
    }

    private String safeFilename(String filename) {
        if (!StringUtils.hasText(filename)) return "resume";
        String clean = filename.replaceAll("[\\r\\n]", "").trim();
        return clean.length() > 255 ? clean.substring(0, 255) : clean;
    }
}
