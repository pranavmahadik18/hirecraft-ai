package com.hirecraft;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.dto.AtsDtos.AtsResult;
import com.hirecraft.dto.AtsDtos.ScoreBreakdown;
import com.hirecraft.dto.InterviewDtos.Evaluation;
import com.hirecraft.dto.InterviewDtos.InterviewReport;
import com.hirecraft.dto.InterviewDtos.QuestionSet;
import com.hirecraft.dto.ResumeDtos.AiBullets;
import com.hirecraft.dto.ResumeDtos.AiSummary;
import com.hirecraft.repository.AnalysisRepository;
import com.hirecraft.repository.InterviewRepository;
import com.hirecraft.repository.ResumeRepository;
import com.hirecraft.repository.UserRepository;
import com.hirecraft.service.GeminiService;
import com.hirecraft.service.ResumeDocumentService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HireCraftIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UserRepository userRepository;
    @Autowired private InterviewRepository interviewRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private AnalysisRepository analysisRepository;
    @Autowired private ResumeDocumentService documentService;
    @MockitoBean private GeminiService geminiService;

    @BeforeEach
    void clearData() {
        interviewRepository.deleteAll();
        resumeRepository.deleteAll();
        analysisRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void authenticatedUserCanCompleteInterviewAndCannotReadAnotherUsersSession() throws Exception {
        String ownerToken = register("owner");
        when(geminiService.generateQuestions(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new QuestionSet(List.of(
                        "How would you design a resilient API?",
                        "How do you test a service?",
                        "Describe a challenging debugging case.",
                        "How do you handle competing priorities?",
                        "What would you improve in a recent project?")));
        when(geminiService.evaluate(anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new Evaluation(85, 80, 90, List.of("Discuss trade-offs"), "Clear and relevant.", "Lead with context and a specific example."));
        when(geminiService.report(anyString(), anyString(), anyString()))
                .thenReturn(new InterviewReport(84, List.of("Clear examples"), List.of("Add more detail"),
                        List.of("Practice system design"), "A strong practice session."));

        MvcResult created = mvc.perform(post("/api/interviews")
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"Java Developer","level":"Fresher","category":"Technical","difficulty":"Medium"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions.length()").value(5))
                .andReturn();
        String interviewId = mapper.readTree(created.getResponse().getContentAsString()).path("_id").asText();

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/interviews/{id}/answer", interviewId)
                            .header("Authorization", bearer(ownerToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"answer\":\"I would start by identifying the requirements and testing the design.\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.evaluation.relevance").value(85));
        }
        mvc.perform(post("/api/interviews/{id}/complete", interviewId)
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.report.overallScore").value(84))
                .andExpect(jsonPath("$.status").value("completed"));

        String otherToken = register("other");
        mvc.perform(get("/api/interviews/{id}", interviewId).header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void savesResumeAndGeneratesPdfAndDocxDocuments() throws Exception {
        String token = register("resume");
        String content = resumeContent();
        MvcResult saved = mvc.perform(post("/api/resumes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Java resume\",\"template\":\"classic\",\"content\":" + content + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Java resume"))
                .andReturn();
        String id = mapper.readTree(saved.getResponse().getContentAsString()).path("_id").asText();

        mvc.perform(get("/api/resumes/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.personal.name").value("Jamie Developer"));
        mvc.perform(post("/api/resumes/export?format=pdf")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Jamie Resume\",\"template\":\"classic\",\"content\":" + content + "}"))
                .andExpect(status().isOk())
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getResponse().getContentAsByteArray())
                        .startsWith("%PDF".getBytes(StandardCharsets.US_ASCII)));
        mvc.perform(post("/api/resumes/export?format=docx")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Jamie Resume\",\"template\":\"classic\",\"content\":" + content + "}"))
                .andExpect(status().isOk())
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getResponse().getContentAsByteArray())
                        .startsWith(new byte[] {'P', 'K'}));
    }

    @Test
    void analyzesResumeTextAgainstJobDescriptionAndPersistsOnlyOwnedResult() throws Exception {
        String token = register("ats");
        when(geminiService.analyze(anyString(), anyString(), anyString())).thenReturn(new AtsResult(
                78, List.of("Java", "Spring"), List.of("Docker"), List.of("CI/CD"), List.of(),
                "Relevant backend project experience.", List.of(), List.of("Mention testing where accurate."),
                List.of("Built a Java service with Spring."), new ScoreBreakdown(80, 75, 70, 85)));
        JsonNode source = mapper.readTree(resumeContent());
        byte[] pdfBytes = documentService.createPdf(source);
        MockMultipartFile file = new MockMultipartFile("resume", "resume.pdf", "application/pdf", pdfBytes);

        mvc.perform(multipart("/api/ats/analyze")
                        .file(file)
                        .param("jobTitle", "Java Backend Developer")
                        .param("jobDescription", "Build reliable Java services with Spring, SQL, REST APIs, unit tests, and CI/CD pipelines for a collaborative engineering team.")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(78))
                .andExpect(jsonPath("$.matchedSkills[0]").value("Java"));
        MockMultipartFile docx = new MockMultipartFile(
                "resume", "resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                documentService.createDocx(source));
        mvc.perform(multipart("/api/ats/analyze")
                        .file(docx)
                        .param("jobTitle", "Java Backend Developer")
                        .param("jobDescription", "Build reliable Java services with Spring, SQL, REST APIs, unit tests, and CI/CD pipelines for a collaborative engineering team.")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(78));
        mvc.perform(get("/api/ats/history").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].score").value(78));
    }

    @Test
    void resumeWritingAssistCallsGeminiService() throws Exception {
        String token = register("writing");
        when(geminiService.summary(anyString(), anyString()))
                .thenReturn(new AiSummary("Early-career developer focused on Java applications."));
        when(geminiService.improveBullets(anyString(), any()))
                .thenReturn(new AiBullets(List.of("Built a Java API for a course project."), List.of("Add a verified outcome if available.")));

        mvc.perform(post("/api/resumes/ai/summary")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"Java Developer\",\"details\":\"Studied Java and built a Spring API for a university project.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value("Early-career developer focused on Java applications."));
        mvc.perform(post("/api/resumes/ai/improve")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"Java Developer\",\"bullets\":[\"Built a Java API for a course project\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bullets[0]").value("Built a Java API for a course project."));
    }

    @Test
    void privateEndpointsRejectRequestsWithoutToken() throws Exception {
        mvc.perform(get("/api/resumes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Sign in to continue."));
    }

    private String register(String suffix) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Jamie Developer\",\"email\":\"" + suffix + "@example.test\",\"password\":\"password-123\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    private String bearer(String token) { return "Bearer " + token; }

    private String resumeContent() {
        return """
                {
                  "personal":{"name":"Jamie Developer","email":"jamie@example.test","phone":"555-0101","location":"Toronto","linkedin":"","website":"","role":"Java Developer","summary":"Early-career developer who builds Java services and web applications."},
                  "education":[{"school":"Example University","degree":"BSc Computer Science","dates":"2022-2026","details":""}],
                  "skills":"Java, Spring, SQL",
                  "experience":[{"company":"Example Lab","role":"Intern","dates":"2025","bullets":["Built a Java service for a class project"]}],
                  "projects":[{"name":"Career API","tech":"Java, Spring","bullets":["Created REST endpoints and tested them"]}],
                  "certifications":"","achievements":""
                }
                """;
    }
}
