package com.hirecraft.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ResumeDtos {
    private ResumeDtos() {}

    public record ResumeRequest(
            @NotBlank @Size(max = 100) String title,
            @NotBlank String template,
            @NotNull JsonNode content) {}

    public record ResumeView(
            @JsonProperty("_id") String id,
            String title,
            String template,
            JsonNode content,
            Instant createdAt,
            Instant updatedAt) {}

    public record SummaryRequest(
            @NotBlank @Size(min = 2, max = 100) String role,
            @NotBlank @Size(min = 20, max = 6000) String details) {}

    public record SummaryResponse(String summary) {}

    public record ImproveRequest(
            @NotBlank @Size(min = 2, max = 100) String role,
            @NotNull @Size(min = 1, max = 12) List<@NotBlank @Size(max = 600) String> bullets) {}

    public record ImproveResponse(List<String> bullets, List<String> suggestions) {}
    public record AiSummary(String summary) {}
    public record AiBullets(List<String> bullets, List<String> suggestions) {}
    public record ExportRequest(String title, String template, @NotNull JsonNode content) {}
    public record ResumeStats(long count) {}
}
