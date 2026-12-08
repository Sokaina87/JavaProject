package com.cyberguard.controller;

import com.cyberguard.dto.AnalysisDtos.EmailAnalysisRequest;
import com.cyberguard.model.EmailAnalysis;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.EmailAnalyzerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/emails")
public class EmailAnalysisController {
    private final CurrentUser current;
    private final EmailAnalyzerService service;

    public EmailAnalysisController(CurrentUser current, EmailAnalyzerService service) {
        this.current = current;
        this.service = service;
    }

    @PostMapping("/analyze")
    public EmailAnalysis analyze(@Valid @RequestBody EmailAnalysisRequest req) {
        return service.analyze(current.get(), req);
    }

    @GetMapping
    public List<EmailAnalysis> history() {
        return service.history(current.get());
    }

    @GetMapping("/{id}")
    public EmailAnalysis get(@PathVariable Long id) {
        return service.get(current.get(), id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(current.get(), id);
        return ResponseEntity.noContent().build();
    }
}
