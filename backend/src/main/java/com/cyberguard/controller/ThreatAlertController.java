package com.cyberguard.controller;

import com.cyberguard.exception.ApiException;
import com.cyberguard.model.AlertStatus;
import com.cyberguard.model.ThreatAlert;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.ThreatAlertService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/alerts")
public class ThreatAlertController {
    private final CurrentUser current;
    private final ThreatAlertService service;

    public ThreatAlertController(CurrentUser current, ThreatAlertService service) {
        this.current = current;
        this.service = service;
    }

    @GetMapping
    public List<ThreatAlert> list(@RequestParam(required = false) String category,
                                  @RequestParam(required = false) String severity,
                                  @RequestParam(required = false) String status) {
        return service.list(current.get(), category, severity, status);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return service.stats(current.get());
    }

    @PatchMapping("/{id}/status")
    public ThreatAlert updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        try {
            return service.updateStatus(current.get(), id, AlertStatus.valueOf(body.getOrDefault("status", "").toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Statut invalide");
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(current.get(), id);
        return ResponseEntity.noContent().build();
    }
}
