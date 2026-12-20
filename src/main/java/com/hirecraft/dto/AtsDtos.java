package com.hirecraft.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.Instant;
import java.util.List;

public final class AtsDtos {
    private AtsDtos() {}

    public record ScoreBreakdown(int skillsMatch, int experienceRelevance, int keywordCoverage, int readability) {}

    public record AtsResult(
            int score,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> missingKeywords,
            List<String> formattingIssues,
            String experienceRelevance,
            List<String> weakBullets,
            List<String> recommendations,
            List<String> improvedBullets,
            ScoreBreakdown scoreBreakdown) {}

    public record AnalysisView(
            @JsonProperty("_id") String id,
            String fileName,
            String jobTitle,
            int score,
            @JsonUnwrapped AtsResult result,
            Instant createdAt) {}

    public record AnalysisHistory(
            @JsonProperty("_id") String id,
            String fileName,
            String jobTitle,
            int score,
            Instant createdAt) {}
    public record AtsStats(Integer latestScore) {}
}
