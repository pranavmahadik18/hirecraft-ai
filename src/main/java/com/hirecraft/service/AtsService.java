package com.hirecraft.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.dto.AtsDtos.AnalysisHistory;
import com.hirecraft.dto.AtsDtos.AnalysisView;
import com.hirecraft.dto.AtsDtos.AtsResult;
import com.hirecraft.dto.AtsDtos.AtsStats;
import com.hirecraft.entity.AnalysisEntity;
import com.hirecraft.exception.ApiException;
import com.hirecraft.repository.AnalysisRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AtsService {
    private final AnalysisRepository analysisRepository;
    private final AuthService authService;
    private final ResumeTextExtractionService extractionService;
    private final GeminiService geminiService;
    private final ObjectMapper objectMapper;

    public AtsService(
            AnalysisRepository analysisRepository,
            AuthService authService,
            ResumeTextExtractionService extractionService,
            GeminiService geminiService,
            ObjectMapper objectMapper) {
        this.analysisRepository = analysisRepository;
        this.authService = authService;
        this.extractionService = extractionService;
        this.geminiService = geminiService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AnalysisView analyze(String userId, MultipartFile resume, String jobTitle, String jobDescription) {
        if (resume == null || resume.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a PDF or DOCX resume to analyze.");
        if (resume.getSize() > 8 * 1024 * 1024) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "The resume file is too large. Maximum size is 8 MB.");
        String text = extractionService.extract(resume);
        if (text.trim().length() < 80) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "We could not extract enough text. Try a text-based PDF or DOCX.");
        }
        String safeTitle = jobTitle == null || jobTitle.isBlank() ? "Target role" : jobTitle.trim();
        AtsResult result = geminiService.analyze(text.substring(0, Math.min(text.length(), 14000)), safeTitle, jobDescription);
        AnalysisEntity saved = analysisRepository.save(new AnalysisEntity(authService.findUser(userId),
                sanitizeFilename(resume.getOriginalFilename()), safeTitle, result.score(), writeJson(result)));
        return view(saved, result);
    }

    @Transactional(readOnly = true)
    public List<AnalysisHistory> history(String userId) {
        return analysisRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(item -> new AnalysisHistory(item.getId(), item.getFileName(), item.getJobTitle(), item.getScore(), item.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AnalysisView get(String userId, String id) {
        AnalysisEntity item = analysisRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Analysis not found."));
        return view(item, readResult(item.getResultJson()));
    }

    @Transactional(readOnly = true)
    public AtsStats stats(String userId) {
        Integer score = analysisRepository.findFirstByUserIdOrderByCreatedAtDesc(userId).map(AnalysisEntity::getScore).orElse(null);
        return new AtsStats(score);
    }

    private AnalysisView view(AnalysisEntity item, AtsResult result) {
        return new AnalysisView(item.getId(), item.getFileName(), item.getJobTitle(), item.getScore(), result, item.getCreatedAt());
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) return "resume";
        String safe = filename.replaceAll("[\\\\/\\p{Cntrl}]", "_").trim();
        return safe.length() > 255 ? safe.substring(safe.length() - 255) : safe;
    }

    private String writeJson(AtsResult result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize ATS analysis.", exception);
        }
    }

    private AtsResult readResult(String json) {
        try {
            return objectMapper.readValue(json, AtsResult.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored ATS analysis is invalid.", exception);
        }
    }
}
