package com.cyberguard.controller;

import com.cyberguard.dto.RecommendationDtos.*;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.RecommendationEngine;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Système de recommandation personnalisé. */
@RestController
public class RecommendationController {
    private final RecommendationEngine engine;
    private final CurrentUser current;

    public RecommendationController(RecommendationEngine engine, CurrentUser current) {
        this.engine = engine;
        this.current = current;
    }

    @GetMapping("/api/recommendations")
    public RecommendationReport report() {
        return engine.report(current.get());
    }

    /** Marque une recommandation comme appliquée (DONE) ou ignorée (DISMISSED). */
    @PutMapping("/api/recommendations/{key}/feedback")
    public RecommendationReport feedback(@PathVariable String key, @Valid @RequestBody FeedbackRequest req) {
        return engine.feedback(current.get(), key, req.status());
    }

    /** Remet une recommandation appliquée/ignorée dans la liste active. */
    @DeleteMapping("/api/recommendations/{key}/feedback")
    public RecommendationReport restore(@PathVariable String key) {
        return engine.restore(current.get(), key);
    }

    @PutMapping("/api/recommendations/technologies")
    public RecommendationReport technologies(@Valid @RequestBody TechnologiesRequest req) {
        return engine.updateTechnologies(current.get(), req.technologies());
    }

    @GetMapping("/api/admin/recommendations/stats")
    public AdminRecommendationStats adminStats() {
        return engine.adminStats();
    }
}
