package com.cyberguard.controller;

import com.cyberguard.dto.AnalysisDtos.UrlCheckRequest;
import com.cyberguard.model.UrlCheck;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.UrlCheckerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/urls")
public class UrlCheckController {
    private final CurrentUser current;
    private final UrlCheckerService service;

    public UrlCheckController(CurrentUser current, UrlCheckerService service) {
        this.current = current;
        this.service = service;
    }

    @PostMapping("/check")
    public UrlCheck check(@Valid @RequestBody UrlCheckRequest req) {
        return service.check(current.get(), req.url());
    }

    @GetMapping
    public List<UrlCheck> history() {
        return service.history(current.get());
    }

    @GetMapping("/{id}")
    public UrlCheck get(@PathVariable Long id) {
        return service.get(current.get(), id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(current.get(), id);
        return ResponseEntity.noContent().build();
    }
}
