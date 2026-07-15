package com.prepline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.prepline.model.entity.QuizQuestion;
import com.prepline.repository.QuizQuestionRepository;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** End-to-end controller/service/repository smoke test using H2 only in the Maven test scope. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:prepline_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "cohere.api.key=",
        "jsearch.api.key=",
        "gnews.api.key=",
        "app.jwt.secret=Q2hhbmdlVGhpc0RlbW9TZWNyZXRCZWZvcmVEZXBsb3ltZW50MTIzNDU2Nzg5MDEyMzQ1Njc4OTA="})
@AutoConfigureMockMvc
class PrepLineApplicationTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private QuizQuestionRepository questionRepository;

    @Test
    void authenticatedCandidateCanCompleteTheResumeLifecycle() throws Exception {
        JsonNode registration = json(mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Avery Candidate\",\"email\":\"avery@example.com\",\"password\":\"securepass123\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.token").isNotEmpty()).andReturn().getResponse().getContentAsString());
        String bearer = "Bearer " + registration.path("token").asText();
        var loginResult = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"avery@example.com\",\"password\":\"securepass123\"}"))
                .andExpect(status().isOk()).andReturn();
        jakarta.servlet.http.Cookie sessionCookie = loginResult.getResponse().getCookie("PREPLINE_AUTH");
        assertThat(sessionCookie).isNotNull();
        mockMvc.perform(get("/api/auth/session").cookie(sessionCookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("avery@example.com"));

        MockMultipartFile resume = new MockMultipartFile("resume", "avery-candidate.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", resumeDocx());
        JsonNode upload = json(mockMvc.perform(multipart("/api/resumes/upload").file(resume)
                .header("Authorization", bearer))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.atsScore").isNumber())
                .andExpect(jsonPath("$.improvementSuggestions.Skills").isNotEmpty())
                .andReturn().getResponse().getContentAsString());
        long resumeId = upload.path("resumeId").asLong();
        assertThat(resumeId).isPositive();

        mockMvc.perform(get("/api/resumes/{id}", resumeId).header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resumeTextArray").isArray());
        mockMvc.perform(get("/api/resumes").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(resumeId));
        mockMvc.perform(post("/api/jobs/resumes/{id}/refresh", resumeId).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"location\":\"Ahmedabad, India and Remote\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(get("/api/jobs/resumes/{id}", resumeId).header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resumeId").value(resumeId))
                .andExpect(jsonPath("$.portalSearches").isArray());
        var upgradedPdf = mockMvc.perform(get("/api/resumes/{id}/upgrade/download", resumeId).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF)).andReturn();
        assertThat(new String(upgradedPdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        var revisionPdf = mockMvc.perform(get("/api/resumes/{id}/interview-revision/download", resumeId).header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF)).andReturn();
        assertThat(new String(revisionPdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        JsonNode savedApplication = json(mockMvc.perform(post("/api/applications").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Java Developer\",\"company\":\"Example Labs\",\"location\":\"Ahmedabad\",\"sourceUrl\":\"https://example.com/jobs/1\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mockMvc.perform(patch("/api/applications/{id}", savedApplication.path("id").asLong()).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"APPLIED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPLIED"));

        JsonNode quiz = json(mockMvc.perform(post("/api/quizzes/generate").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"resumeId\":" + resumeId + ",\"questionCount\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questions.length()").value(3)).andReturn().getResponse().getContentAsString());
        List<QuizQuestion> generatedQuestions = questionRepository.findByBatchIdAndUserIdOrderByIdAsc(quiz.path("quizId").asText(), 1L);
        List<Map<String, Object>> answers = generatedQuestions.stream().map(question -> Map.<String, Object>of("questionId", question.getId(), "userAnswer", question.getCorrectAnswer())).toList();
        mockMvc.perform(post("/api/quizzes/{batch}/submit", quiz.path("quizId").asText()).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(100));
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalResumesUploaded").value(1)).andExpect(jsonPath("$.historicalQuizCompletions").value(1));
        mockMvc.perform(delete("/api/resumes/{id}", resumeId).header("Authorization", bearer)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalResumesUploaded").value(0));

        // Five different resume domains verify MCQ JSON shape, four options, and answer integrity.
        for (String[] topic : List.of(
                new String[]{"pharma", "Production Chemist", "GMP, BMR, reactor operation, pharmaceutical manufacturing"},
                new String[]{"finance", "Financial Analyst", "budgeting, variance analysis, financial reporting, Excel"},
                new String[]{"education", "Science Teacher", "lesson planning, student assessment, classroom management"},
                new String[]{"manufacturing", "Quality Supervisor", "quality inspection, SOP compliance, process improvement"})) {
            MockMultipartFile topicResume = new MockMultipartFile("resume", topic[0] + ".docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", resumeForTopic(topic[1], topic[2]));
            JsonNode topicUpload = json(mockMvc.perform(multipart("/api/resumes/upload").file(topicResume).header("Authorization", bearer))
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
            JsonNode practice = json(mockMvc.perform(post("/api/quizzes/generate").header("Authorization", bearer)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"resumeId\":" + topicUpload.path("resumeId").asLong() + ",\"questionCount\":3}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.questions.length()").value(3)).andReturn().getResponse().getContentAsString());
            List<QuizQuestion> topicQuestions = questionRepository.findByBatchIdAndUserIdOrderByIdAsc(practice.path("quizId").asText(), 1L);
            assertThat(topicQuestions).hasSize(3);
            topicQuestions.forEach(question -> { assertThat(question.getOptions()).hasSize(4); assertThat(question.getOptions()).contains(question.getCorrectAnswer()); });
        }
    }

    private byte[] resumeForTopic(String role, String skills) throws Exception {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("Candidate | candidate@example.com");
            document.createParagraph().createRun().setText("DESIGNATION: " + role);
            document.createParagraph().createRun().setText("EXPERIENCE: Demonstrated responsibilities in " + skills + ".");
            document.createParagraph().createRun().setText("SKILLS: " + skills);
            document.write(output); return output.toByteArray();
        }
    }

    private byte[] resumeDocx() throws Exception {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("Avery Candidate | avery@example.com");
            document.createParagraph().createRun().setText("SUMMARY");
            document.createParagraph().createRun().setText("Java developer building secure Spring Boot services and REST APIs.");
            document.createParagraph().createRun().setText("EXPERIENCE");
            document.createParagraph().createRun().setText("Developed SQL-backed APIs, optimized performance, and led Git-based delivery.");
            document.createParagraph().createRun().setText("SKILLS");
            document.createParagraph().createRun().setText("Java, Spring Boot, SQL, Docker, AWS, Git, REST API");
            document.write(output);
            return output.toByteArray();
        }
    }

    private JsonNode json(String content) throws Exception { return objectMapper.readTree(content); }
}
