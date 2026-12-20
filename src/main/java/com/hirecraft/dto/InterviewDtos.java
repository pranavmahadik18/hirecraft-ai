package com.hirecraft.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class InterviewDtos {
    private InterviewDtos() {}

    public record InterviewConfig(
            @NotBlank @Size(min = 2, max = 100) String role,
            @NotBlank String level,
            @NotBlank String category,
            @NotBlank String difficulty) {}

    public record AnswerRequest(@NotBlank @Size(max = 6000) String answer) {}
    public record QuestionSet(List<String> questions) {}
    public record Evaluation(
            int relevance,
            int technicalAccuracy,
            int communication,
            List<String> missingConcepts,
            String feedback,
            String improvedAnswer) {}
    public record InterviewReport(
            int overallScore,
            List<String> strengths,
            List<String> weaknesses,
            List<String> recommendations,
            String summary) {}
    public record QuestionView(String question, String answer, Map<String, Object> feedback) {}
    public record InterviewView(
            @JsonProperty("_id") String id,
            String role,
            String level,
            String category,
            String difficulty,
            List<QuestionView> questions,
            Map<String, Object> report,
            String status,
            Instant createdAt,
            Instant updatedAt) {}
    public record AnswerResult(int index, Evaluation evaluation, boolean isLast) {}
    public record InterviewStats(long completed, Integer latestScore) {}
    public record TranscriptResponse(String transcript) {}
}
