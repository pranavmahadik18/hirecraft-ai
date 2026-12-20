package com.hirecraft.controller;

import com.hirecraft.dto.AtsDtos.AnalysisHistory;
import com.hirecraft.dto.AtsDtos.AnalysisView;
import com.hirecraft.dto.AtsDtos.AtsStats;
import com.hirecraft.service.AtsService;
import java.security.Principal;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ats")
public class AtsController {
    private final AtsService atsService;

    public AtsController(AtsService atsService) { this.atsService = atsService; }

    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalysisView analyze(
            Principal principal,
            @RequestParam("resume") MultipartFile resume,
            @RequestParam("jobDescription") String jobDescription,
            @RequestParam(value = "jobTitle", required = false) String jobTitle) {
        if (jobDescription == null || jobDescription.trim().length() < 80 || jobDescription.length() > 12000) {
            throw new com.hirecraft.exception.ApiException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Job description must contain between 80 and 12,000 characters.");
        }
        return atsService.analyze(principal.getName(), resume, jobTitle, jobDescription.trim());
    }

    @GetMapping("/history")
    public List<AnalysisHistory> history(Principal principal) { return atsService.history(principal.getName()); }

    @GetMapping("/stats")
    public AtsStats stats(Principal principal) { return atsService.stats(principal.getName()); }

    @GetMapping("/{id}")
    public AnalysisView get(Principal principal, @PathVariable String id) {
        return atsService.get(principal.getName(), id);
    }
}
