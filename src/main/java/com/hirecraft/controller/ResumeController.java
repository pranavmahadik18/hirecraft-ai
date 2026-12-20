package com.hirecraft.controller;

import com.hirecraft.dto.ResumeDtos.ExportRequest;
import com.hirecraft.dto.ResumeDtos.ImproveRequest;
import com.hirecraft.dto.ResumeDtos.ImproveResponse;
import com.hirecraft.dto.ResumeDtos.ResumeRequest;
import com.hirecraft.dto.ResumeDtos.ResumeStats;
import com.hirecraft.dto.ResumeDtos.ResumeView;
import com.hirecraft.dto.ResumeDtos.SummaryRequest;
import com.hirecraft.dto.ResumeDtos.SummaryResponse;
import com.hirecraft.exception.ApiException;
import com.hirecraft.service.ResumeDocumentService;
import com.hirecraft.service.ResumeService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {
    private final ResumeService resumeService;
    private final ResumeDocumentService documentService;

    public ResumeController(ResumeService resumeService, ResumeDocumentService documentService) {
        this.resumeService = resumeService;
        this.documentService = documentService;
    }

    @GetMapping
    public List<ResumeView> list(Principal principal) { return resumeService.list(principal.getName()); }

    @GetMapping("/stats")
    public ResumeStats stats(Principal principal) { return resumeService.stats(principal.getName()); }

    @GetMapping("/{id}")
    public ResumeView get(Principal principal, @PathVariable String id) {
        return resumeService.get(principal.getName(), id);
    }

    @PostMapping
    public ResponseEntity<ResumeView> create(Principal principal, @Valid @RequestBody ResumeRequest request) {
        return ResponseEntity.status(201).body(resumeService.create(principal.getName(), request));
    }

    @PutMapping("/{id}")
    public ResumeView update(
            Principal principal, @PathVariable String id, @Valid @RequestBody ResumeRequest request) {
        return resumeService.update(principal.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Principal principal, @PathVariable String id) {
        resumeService.delete(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/ai/summary")
    public SummaryResponse summary(@Valid @RequestBody SummaryRequest request) {
        return new SummaryResponse(resumeService.summary(request.role(), request.details()).summary());
    }

    @PostMapping("/ai/improve")
    public ImproveResponse improve(@Valid @RequestBody ImproveRequest request) {
        var result = resumeService.improve(request);
        return new ImproveResponse(result.bullets(), result.suggestions());
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "pdf") String format,
            @Valid @RequestBody ExportRequest request) {
        var content = resumeService.validateExportContent(request.content());
        String baseName = request.title() == null || request.title().isBlank() ? "hirecraft-resume" : request.title();
        String safeName = baseName.replaceAll("[^A-Za-z0-9._-]", "_").replaceAll("^_+|_+$", "");
        if (safeName.isBlank()) safeName = "hirecraft-resume";
        String template = request.template() == null || request.template().isBlank() ? "classic" : request.template();
        byte[] bytes;
        MediaType mediaType;
        String extension;
        if ("pdf".equalsIgnoreCase(format)) {
            bytes = documentService.createPdf(content, template);
            mediaType = MediaType.APPLICATION_PDF;
            extension = "pdf";
        } else if ("docx".equalsIgnoreCase(format)) {
            bytes = documentService.createDocx(content, template);
            mediaType = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            extension = "docx";
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose pdf or docx as the export format.");
        }
        String filename = safeName + "." + extension;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(bytes);
    }
}
