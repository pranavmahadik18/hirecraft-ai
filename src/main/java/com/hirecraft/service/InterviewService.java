package com.hirecraft.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirecraft.dto.InterviewDtos.AnswerResult;
import com.hirecraft.dto.InterviewDtos.Evaluation;
import com.hirecraft.dto.InterviewDtos.InterviewConfig;
import com.hirecraft.dto.InterviewDtos.InterviewReport;
import com.hirecraft.dto.InterviewDtos.InterviewStats;
import com.hirecraft.dto.InterviewDtos.InterviewView;
import com.hirecraft.dto.InterviewDtos.QuestionView;
import com.hirecraft.entity.InterviewEntity;
import com.hirecraft.entity.InterviewQuestionEntity;
import com.hirecraft.exception.ApiException;
import com.hirecraft.repository.InterviewRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewService {
    private static final List<String> LEVELS = List.of("Fresher", "Intermediate", "Experienced");
    private static final List<String> CATEGORIES = List.of("Technical", "HR", "Behavioral", "Mixed");
    private static final List<String> DIFFICULTIES = List.of("Easy", "Medium", "Hard");

    private final InterviewRepository interviewRepository;
    private final AuthService authService;
    private final GeminiService geminiService;
    private final ObjectMapper objectMapper;

    public InterviewService(
            InterviewRepository interviewRepository,
            AuthService authService,
            GeminiService geminiService,
            ObjectMapper objectMapper) {
        this.interviewRepository = interviewRepository;
        this.authService = authService;
        this.geminiService = geminiService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public InterviewView create(String userId, InterviewConfig config) {
        if (!LEVELS.contains(config.level()) || !CATEGORIES.contains(config.category()) || !DIFFICULTIES.contains(config.difficulty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a supported level, interview category, and difficulty.");
        }
        var generated = geminiService.generateQuestions(config.role().trim(), config.level(), config.category(), config.difficulty());
        InterviewEntity interview = new InterviewEntity(authService.findUser(userId), config.role().trim(),
                config.level(), config.category(), config.difficulty());
        generated.questions().forEach(interview::addQuestion);
        return toView(interviewRepository.save(interview));
    }

    @Transactional(readOnly = true)
    public List<InterviewView> history(String userId) {
        return interviewRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public InterviewView get(String userId, String id) {
        return toView(findOwned(userId, id));
    }

    @Transactional(readOnly = true)
    public InterviewStats stats(String userId) {
        long count = interviewRepository.countByUserIdAndStatus(userId, "completed");
        Integer score = interviewRepository.findFirstByUserIdAndStatusOrderByUpdatedAtDesc(userId, "completed")
                .map(item -> readReport(item.getReportJson()))
                .filter(Objects::nonNull)
                .map(report -> report.get("overallScore"))
                .filter(Number.class::isInstance)
                .map(value -> ((Number) value).intValue())
                .orElse(null);
        return new InterviewStats(count, score);
    }

    @Transactional
    public AnswerResult answer(String userId, String id, String answer) {
        InterviewEntity interview = findOwned(userId, id);
        if (!"in_progress".equals(interview.getStatus())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Active interview not found.");
        }
        int index = -1;
        for (int i = 0; i < interview.getQuestions().size(); i++) {
            if (interview.getQuestions().get(i).getFeedbackJson() == null) {
                index = i;
                break;
            }
        }
        if (index < 0) throw new ApiException(HttpStatus.CONFLICT, "All questions have already been answered.");
        InterviewQuestionEntity question = interview.getQuestions().get(index);
        Evaluation evaluation = geminiService.evaluate(interview.getRole(), interview.getLevel(),
                interview.getCategory(), interview.getDifficulty(), question.getQuestion(), answer.trim());
        question.setAnswer(answer.trim());
        question.setFeedbackJson(writeJson(evaluation));
        interviewRepository.save(interview);
        return new AnswerResult(index, evaluation, index == interview.getQuestions().size() - 1);
    }

    @Transactional
    public InterviewView complete(String userId, String id) {
        InterviewEntity interview = findOwned(userId, id);
        if (interview.getQuestions().stream().anyMatch(question -> question.getFeedbackJson() == null)) {
            throw new ApiException(HttpStatus.CONFLICT, "Answer every question before completing the interview.");
        }
        if (interview.getReportJson() == null) {
            List<Map<String, Object>> evaluatedAnswers = interview.getQuestions().stream().map(question -> Map.<String, Object>of(
                    "question", question.getQuestion(),
                    "answer", question.getAnswer(),
                    "evaluation", readMap(question.getFeedbackJson()))).toList();
            InterviewReport report = geminiService.report(interview.getRole(), interview.getLevel(), writeJson(evaluatedAnswers));
            interview.setReportJson(writeJson(report));
            interview.setStatus("completed");
            interviewRepository.save(interview);
        }
        return toView(interview);
    }

    private InterviewEntity findOwned(String userId, String id) {
        return interviewRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Interview not found."));
    }

    private InterviewView toView(InterviewEntity interview) {
        List<QuestionView> questions = interview.getQuestions().stream().map(question ->
                new QuestionView(question.getQuestion(), question.getAnswer(), readMap(question.getFeedbackJson()))).toList();
        return new InterviewView(interview.getId(), interview.getRole(), interview.getLevel(), interview.getCategory(),
                interview.getDifficulty(), questions, readMap(interview.getReportJson()), interview.getStatus(),
                interview.getCreatedAt(), interview.getUpdatedAt());
    }

    private Map<String, Object> readReport(String json) {
        return readMap(json);
    }

    private Map<String, Object> readMap(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored interview JSON is invalid.", exception);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize interview data.", exception);
        }
    }
}
