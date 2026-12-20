package com.hirecraft.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.dto.AtsDtos.AtsResult;
import com.hirecraft.dto.InterviewDtos.Evaluation;
import com.hirecraft.dto.InterviewDtos.InterviewReport;
import com.hirecraft.dto.InterviewDtos.QuestionSet;
import com.hirecraft.dto.InterviewDtos.TranscriptResponse;
import com.hirecraft.dto.ResumeDtos.AiBullets;
import com.hirecraft.dto.ResumeDtos.AiSummary;
import com.hirecraft.exception.ApiException;
import java.net.URI;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;

@Service
public class GeminiService {
    private static final Logger logger = LoggerFactory.getLogger(GeminiService.class);
    private static final int MAX_ATTEMPTS = 2;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;

    public GeminiService(
            RestClient geminiRestClient,
            ObjectMapper objectMapper,
            @Value("${hirecraft.gemini.api-key}") String apiKey,
            @Value("${hirecraft.gemini.model}") String model) {
        this.restClient = geminiRestClient;
        this.objectMapper = objectMapper;
        this.apiKey = normalizeKey(apiKey);
        this.model = model == null ? "" : model.trim();
    }

    public QuestionSet generateQuestions(String role, String level, String category, String difficulty) {
        QuestionSet result = parse(generate("""
                Act as an expert interviewer. Generate exactly 5 distinct %s %s interview questions for a %s %s candidate.
                Questions must be role-specific and assess real ability. Return JSON: {"questions":["..."]}.
                """.formatted(difficulty, category, level, role)), QuestionSet.class);
        if (result.questions() == null || result.questions().size() < 3 || result.questions().size() > 10
                || result.questions().stream().anyMatch(value -> value == null || value.trim().length() < 8)) {
            throw invalidResponse();
        }
        return result;
    }

    public Evaluation evaluate(String role, String level, String category, String difficulty, String question, String answer) {
        Evaluation result = parse(generate("""
                Evaluate this candidate answer fairly and specifically. Candidate role: %s (%s), category %s, difficulty %s.
                Question: %s
                Candidate answer: %s
                Score relevance, technicalAccuracy, and communication separately from 0 to 100. Do not invent claims about the candidate.
                Return only JSON with keys relevance, technicalAccuracy, communication, missingConcepts (array), feedback, improvedAnswer.
                """.formatted(role, level, category, difficulty, question, answer)), Evaluation.class);
        if (!score(result.relevance()) || !score(result.technicalAccuracy()) || !score(result.communication())
                || result.feedback() == null || result.improvedAnswer() == null || result.missingConcepts() == null) {
            throw invalidResponse();
        }
        return result;
    }

    public InterviewReport report(String role, String level, String answersJson) {
        InterviewReport result = parse(generate("""
                Create a balanced final report for a %s interview at %s level.
                Evaluated answers: %s
                Return JSON with overallScore (0-100), strengths (array), weaknesses (array), recommendations (array), summary (string).
                Be specific and do not infer facts not present.
                """.formatted(role, level, answersJson)), InterviewReport.class);
        if (!score(result.overallScore()) || result.strengths() == null || result.weaknesses() == null
                || result.recommendations() == null || result.summary() == null) throw invalidResponse();
        return result;
    }

    public AiSummary summary(String role, String details) {
        AiSummary result = parse(generate("""
                Write a concise professional resume summary for target role %s, based only on these user-provided facts.
                Never add skills, employers, credentials or achievements absent from the source.
                Facts: %s
                Return JSON {"summary":"..."}.
                """.formatted(role, details)), AiSummary.class);
        if (result.summary() == null || result.summary().trim().length() < 20) throw invalidResponse();
        return result;
    }

    public AiBullets improveBullets(String role, List<String> bullets) {
        AiBullets result = parse(generate("""
                Improve these resume bullets for target role %s. Preserve only facts in the originals; do not make up numbers,
                technologies, outcomes, or responsibilities. Use clear action verbs and concise language.
                Originals: %s
                Return JSON {"bullets":["..."],"suggestions":["..."]}.
                """.formatted(role, asJson(bullets))), AiBullets.class);
        if (result.bullets() == null || result.bullets().size() != bullets.size()
                || result.bullets().stream().anyMatch(value -> value == null || value.trim().length() < 5)
                || result.suggestions() == null) throw invalidResponse();
        return result;
    }

    public AtsResult analyze(String resumeText, String jobTitle, String jobDescription) {
        AtsResult result = parse(generate("""
                Analyze resume fit against this job description. This is only an estimated compatibility score, never a company's actual ATS score.
                Use transparent criteria: skills match, experience relevance, keyword coverage and readability. Only treat a skill as matched
                if it appears in the resume. Never infer candidate claims.
                Resume text: %s
                Job title: %s
                Job description: %s
                Return JSON: {"score":0,"matchedSkills":[],"missingSkills":[],"missingKeywords":[],"formattingIssues":[],
                "experienceRelevance":"","weakBullets":[],"recommendations":[],"improvedBullets":[],
                "scoreBreakdown":{"skillsMatch":0,"experienceRelevance":0,"keywordCoverage":0,"readability":0}}.
                Each score is 0-100. Improved bullets must be grounded strictly in resume text.
                """.formatted(resumeText, jobTitle, jobDescription)), AtsResult.class);
        if (!score(result.score()) || result.scoreBreakdown() == null
                || !score(result.scoreBreakdown().skillsMatch())
                || !score(result.scoreBreakdown().experienceRelevance())
                || !score(result.scoreBreakdown().keywordCoverage())
                || !score(result.scoreBreakdown().readability())
                || result.matchedSkills() == null || result.missingSkills() == null
                || result.missingKeywords() == null || result.formattingIssues() == null
                || result.experienceRelevance() == null || result.weakBullets() == null
                || result.recommendations() == null || result.improvedBullets() == null) {
            throw invalidResponse();
        }
        return result;
    }

    public TranscriptResponse transcribeAudio(byte[] audioBytes, String mimeType) {
        if (audioBytes == null || audioBytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No audio was recorded. Please try again.");
        }
        String safeMime = (mimeType == null || mimeType.isBlank()) ? "audio/webm" : mimeType.split(";")[0].trim();
        String base64 = Base64.getEncoder().encodeToString(audioBytes);
        List<Map<String, Object>> parts = List.of(
                Map.of("text", "Transcribe the candidate's spoken interview answer accurately into plain text. "
                        + "If there is no intelligible speech, return {\"transcript\":\"\"}. "
                        + "Return only JSON: {\"transcript\":\"...\"}."),
                Map.of("inlineData", Map.of("mimeType", safeMime, "data", base64)));
        TranscriptResponse result = parse(generateWithParts(parts), TranscriptResponse.class);
        if (result.transcript() == null) {
            throw invalidResponse();
        }
        return new TranscriptResponse(result.transcript().trim());
    }

    private JsonNode generate(String prompt) {
        return generateWithParts(List.of(Map.of("text", prompt)));
    }

    private JsonNode generateWithParts(List<Map<String, Object>> parts) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI is not configured. Add GEMINI_API_KEY to the server environment.");
        }
        if (apiKey.equalsIgnoreCase("your-gemini-api-key") || apiKey.equalsIgnoreCase("your_api_key")) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "GEMINI_API_KEY is still set to a placeholder. Set a real key from Google AI Studio and restart the backend.");
        }
        if (!model.matches("[A-Za-z0-9._-]{1,100}")) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GEMINI_MODEL contains an invalid model name.");
        }
        URI endpoint = URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent");
        Map<String, Object> request = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", parts)),
                "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0.3));
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                JsonNode response = restClient.post().uri(endpoint)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request).retrieve().body(JsonNode.class);
                JsonNode text = response == null ? null
                        : response.path("candidates").path(0).path("content").path("parts").path(0).path("text");
                if (text == null || !text.isTextual()) throw invalidResponse();
                return objectMapper.readTree(text.asText());
            } catch (RestClientResponseException exception) {
                int status = exception.getStatusCode().value();
                if (status == 429) {
                    throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI request limit reached. Wait a moment and try again.");
                }
                if (exception.getStatusCode().is5xxServerError() && attempt < MAX_ATTEMPTS) {
                    logger.warn("Gemini API returned HTTP status {}; retrying once.", status);
                    waitBeforeRetry();
                    continue;
                }
                String summary = safeErrorSummary(exception);
                logger.warn("Gemini API returned HTTP status {}: {}", status, summary);
                throw mapGeminiHttpError(status, summary);
            } catch (ResourceAccessException exception) {
                if (attempt < MAX_ATTEMPTS) {
                    logger.warn("Gemini API transport failed; retrying once: {}", safeTransportSummary(exception));
                    waitBeforeRetry();
                    continue;
                }
                logger.warn("Gemini API transport failed: {}", safeTransportSummary(exception));
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The AI service is temporarily unavailable.");
            } catch (RestClientException exception) {
                logger.warn("Gemini API request failed: {}", safeTransportSummary(exception));
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The AI service is temporarily unavailable.");
            } catch (JsonProcessingException exception) {
                throw invalidResponse();
            }
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The AI service is temporarily unavailable.");
    }

    private ApiException mapGeminiHttpError(int status, String summary) {
        String lower = summary.toLowerCase();
        if (status == 400 && (lower.contains("api_key_invalid") || lower.contains("api key not valid"))) {
            return new ApiException(HttpStatus.BAD_GATEWAY,
                    "GEMINI_API_KEY is invalid. Create a valid key in Google AI Studio, update GEMINI_API_KEY, and restart the backend.");
        }
        if (status == 401 || status == 403) {
            return new ApiException(HttpStatus.BAD_GATEWAY,
                    "GEMINI_API_KEY was rejected or does not have access to " + model + ". Check the key in Google AI Studio and restart the backend.");
        }
        if (status == 404) {
            return new ApiException(HttpStatus.BAD_GATEWAY,
                    "Gemini model '" + model + "' was not found. Check GEMINI_MODEL and restart the backend.");
        }
        if (status >= 500) {
            return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI service is temporarily unavailable. Please try again.");
        }
        return new ApiException(HttpStatus.BAD_GATEWAY,
                "The AI service could not complete this request (HTTP " + status + "). Check the backend console for details.");
    }

    private String safeErrorSummary(RestClientResponseException exception) {
        try {
            JsonNode error = objectMapper.readTree(exception.getResponseBodyAsString()).path("error");
            String status = error.path("status").asText("unknown");
            String message = redact(error.path("message").asText("No provider message."));
            return status + ": " + message;
        } catch (JsonProcessingException exceptionDuringParsing) {
            return "Provider response did not contain a structured error.";
        }
    }

    private String safeTransportSummary(RestClientException exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        if (message == null || message.isBlank()) message = "No additional details.";
        return cause.getClass().getSimpleName() + ": " + redact(message);
    }

    private String normalizeKey(String rawKey) {
        if (rawKey == null) return "";
        String value = rawKey.trim();
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            value = value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private String redact(String message) {
        if (apiKey != null && !apiKey.isBlank()) message = message.replace(apiKey, "[REDACTED]");
        message = message.replaceAll("(?i)(AIza[0-9A-Za-z_-]{20,}|AQ\\.[0-9A-Za-z_-]{20,})", "[REDACTED]");
        message = message.replaceAll("(?i)(key=)[^\\s&]+", "$1[REDACTED]");
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    private void waitBeforeRetry() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The AI request was interrupted. Please retry.");
        }
    }

    private <T> T parse(JsonNode json, Class<T> target) {
        try {
            return objectMapper.treeToValue(json, target);
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw invalidResponse();
        }
    }

    private String asJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize AI request.", exception);
        }
    }

    private boolean score(int value) { return value >= 0 && value <= 100; }

    private ApiException invalidResponse() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "AI returned an invalid response. Please retry.");
    }
}
