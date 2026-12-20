package com.hirecraft.controller;

import com.hirecraft.dto.InterviewDtos.AnswerRequest;
import com.hirecraft.dto.InterviewDtos.AnswerResult;
import com.hirecraft.dto.InterviewDtos.InterviewConfig;
import com.hirecraft.dto.InterviewDtos.InterviewStats;
import com.hirecraft.dto.InterviewDtos.InterviewView;
import com.hirecraft.dto.InterviewDtos.TranscriptResponse;
import com.hirecraft.exception.ApiException;
import com.hirecraft.service.GeminiService;
import com.hirecraft.service.InterviewService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {
    private final InterviewService interviewService;
    private final GeminiService geminiService;

    public InterviewController(InterviewService interviewService, GeminiService geminiService) {
        this.interviewService = interviewService;
        this.geminiService = geminiService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewView create(Principal principal, @Valid @RequestBody InterviewConfig request) {
        return interviewService.create(principal.getName(), request);
    }

    @GetMapping("/history")
    public List<InterviewView> history(Principal principal) {
        return interviewService.history(principal.getName());
    }

    @GetMapping("/stats")
    public InterviewStats stats(Principal principal) {
        return interviewService.stats(principal.getName());
    }

    @GetMapping("/{id}")
    public InterviewView get(Principal principal, @PathVariable String id) {
        return interviewService.get(principal.getName(), id);
    }

    @PostMapping("/{id}/answer")
    public AnswerResult answer(
            Principal principal, @PathVariable String id, @Valid @RequestBody AnswerRequest request) {
        return interviewService.answer(principal.getName(), id, request.answer());
    }

    @PostMapping("/{id}/complete")
    public InterviewView complete(Principal principal, @PathVariable String id) {
        return interviewService.complete(principal.getName(), id);
    }

    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TranscriptResponse transcribe(@RequestParam("audio") MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No audio was recorded. Please speak and try again.");
        }
        if (audio.getSize() > 8 * 1024 * 1024) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Audio clip is too large. Keep each answer under 8 MB.");
        }
        String contentType = audio.getContentType();
        if (contentType != null && !contentType.startsWith("audio/") && !contentType.startsWith("video/webm")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported audio format.");
        }
        try {
            return geminiService.transcribeAudio(audio.getBytes(), contentType);
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read the recorded audio.");
        }
    }
}
