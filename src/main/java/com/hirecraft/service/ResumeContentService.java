package com.hirecraft.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.exception.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ResumeContentService {
    private final ObjectMapper objectMapper;

    public ResumeContentService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String validateAndSerialize(JsonNode content) {
        if (content == null || !content.isObject()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume content must be a JSON object.");
        }
        if (content.toString().length() > 50000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume content is too large.");
        }
        JsonNode personal = content.path("personal");
        if (!personal.isObject()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume personal details are required.");
        }
        validateText(personal, "name", 100);
        validateText(personal, "email", 254);
        validateText(personal, "phone", 40);
        validateText(personal, "location", 100);
        validateText(personal, "linkedin", 200);
        validateText(personal, "website", 200);
        validateText(personal, "role", 100);
        validateText(personal, "summary", 1600);
        validateText(content, "skills", 1200);
        validateText(content, "certifications", 1200);
        validateText(content, "achievements", 1200);
        validateEntries(content, "education", List.of("school", "degree", "dates", "details"), 10);
        validateEntries(content, "experience", List.of("company", "role", "dates"), 10);
        validateEntries(content, "projects", List.of("name", "tech"), 12);
        return content.toString();
    }

    public JsonNode read(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception exception) {
            throw new IllegalStateException("Stored resume JSON is invalid.", exception);
        }
    }

    private void validateEntries(JsonNode content, String key, List<String> fields, int maxEntries) {
        JsonNode entries = content.path(key);
        if (entries.isMissingNode()) return;
        if (!entries.isArray() || entries.size() > maxEntries) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume " + key + " must be a list with at most " + maxEntries + " entries.");
        }
        for (JsonNode entry : entries) {
            if (!entry.isObject()) throw new ApiException(HttpStatus.BAD_REQUEST, "Resume " + key + " entries must be objects.");
            for (String field : fields) validateText(entry, field, field.equals("dates") ? 80 : field.equals("tech") ? 200 : 160);
            JsonNode bullets = entry.path("bullets");
            if (bullets.isMissingNode()) continue;
            if (!bullets.isArray() || bullets.size() > 12) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Resume entry bullets must be a list with at most 12 items.");
            }
            for (JsonNode bullet : bullets) {
                if (!bullet.isTextual() || bullet.asText().length() > 600) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Each resume bullet must be text with at most 600 characters.");
                }
            }
        }
    }

    private void validateText(JsonNode object, String field, int maxLength) {
        JsonNode value = object.path(field);
        if (!value.isMissingNode() && !value.isNull()
                && (!value.isTextual() || value.asText().length() > maxLength)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume field '" + field + "' must be text with at most " + maxLength + " characters.");
        }
    }
}
