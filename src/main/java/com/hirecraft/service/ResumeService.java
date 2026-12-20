package com.hirecraft.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.dto.ResumeDtos.AiBullets;
import com.hirecraft.dto.ResumeDtos.AiSummary;
import com.hirecraft.dto.ResumeDtos.ImproveRequest;
import com.hirecraft.dto.ResumeDtos.ResumeRequest;
import com.hirecraft.dto.ResumeDtos.ResumeStats;
import com.hirecraft.dto.ResumeDtos.ResumeView;
import com.hirecraft.exception.ApiException;
import com.hirecraft.entity.ResumeEntity;
import com.hirecraft.repository.ResumeRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResumeService {
    private final ResumeRepository resumeRepository;
    private final AuthService authService;
    private final ResumeContentService contentService;
    private final GeminiService geminiService;
    private final ObjectMapper objectMapper;

    public ResumeService(
            ResumeRepository resumeRepository,
            AuthService authService,
            ResumeContentService contentService,
            GeminiService geminiService,
            ObjectMapper objectMapper) {
        this.resumeRepository = resumeRepository;
        this.authService = authService;
        this.contentService = contentService;
        this.geminiService = geminiService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ResumeView> list(String userId) {
        return resumeRepository.findAllByUserIdOrderByUpdatedAtDesc(userId).stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public ResumeView get(String userId, String id) {
        return toView(findOwned(userId, id));
    }

    @Transactional
    public ResumeView create(String userId, ResumeRequest request) {
        validateTemplate(request.template());
        String content = contentService.validateAndSerialize(request.content());
        ResumeEntity resume = new ResumeEntity(authService.findUser(userId), request.title().trim(),
                request.template(), content);
        return toView(resumeRepository.save(resume));
    }

    @Transactional
    public ResumeView update(String userId, String id, ResumeRequest request) {
        validateTemplate(request.template());
        ResumeEntity resume = findOwned(userId, id);
        resume.update(request.title().trim(), request.template(), contentService.validateAndSerialize(request.content()));
        return toView(resumeRepository.save(resume));
    }

    @Transactional
    public void delete(String userId, String id) {
        ResumeEntity resume = findOwned(userId, id);
        resumeRepository.delete(resume);
    }

    @Transactional(readOnly = true)
    public ResumeStats stats(String userId) {
        return new ResumeStats(resumeRepository.countByUserId(userId));
    }

    public AiSummary summary(String role, String details) {
        return geminiService.summary(role, details);
    }

    public AiBullets improve(ImproveRequest request) {
        return geminiService.improveBullets(request.role(), request.bullets());
    }

    public JsonNode validateExportContent(JsonNode content) {
        contentService.validateAndSerialize(content);
        return content;
    }

    private void validateTemplate(String template) {
        if (!List.of("classic", "modern").contains(template)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose the classic or modern resume template.");
        }
    }

    private ResumeEntity findOwned(String userId, String id) {
        return resumeRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Resume not found."));
    }

    private ResumeView toView(ResumeEntity resume) {
        try {
            return new ResumeView(resume.getId(), resume.getTitle(), resume.getTemplate(),
                    objectMapper.readTree(resume.getContentJson()), resume.getCreatedAt(), resume.getUpdatedAt());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored resume JSON is invalid.", exception);
        }
    }
}
