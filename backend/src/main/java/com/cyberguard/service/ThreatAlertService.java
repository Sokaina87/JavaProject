package com.cyberguard.service;

import com.cyberguard.exception.ApiException;
import com.cyberguard.model.*;
import com.cyberguard.repository.ThreatAlertRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ThreatAlertService {

    private final ThreatAlertRepository repo;
    private final RecommendationService recommendations;
    private final ActivityService activity;

    public ThreatAlertService(ThreatAlertRepository repo, RecommendationService recommendations, ActivityService activity) {
        this.repo = repo;
        this.recommendations = recommendations;
        this.activity = activity;
    }

    @Transactional
    public ThreatAlert createForUser(User user, String title, String description, AttackCategory category,
                                     RiskLevel severity, int score, String source, String mitreTechniqueId) {
        ThreatAlert a = new ThreatAlert();
        a.setUser(user);
        a.setTitle(title);
        a.setDescription(description);
        a.setCategory(category);
        a.setSeverity(severity);
        a.setRiskScore(score);
        a.setSource(source);
        a.setMitreTechniqueId(mitreTechniqueId);
        a.setRecommendation(recommendations.forAlert(category));
        return repo.save(a);
    }

    public List<ThreatAlert> list(User user, String category, String severity, String status) {
        List<ThreatAlert> all = user.getRole() == Role.ADMIN ? repo.findAllByOrderByCreatedAtDesc() : repo.findVisibleTo(user);
        return all.stream()
                .filter(a -> category == null || category.isBlank() || a.getCategory().name().equalsIgnoreCase(category))
                .filter(a -> severity == null || severity.isBlank() || a.getSeverity().name().equalsIgnoreCase(severity))
                .filter(a -> status == null || status.isBlank() || a.getStatus().name().equalsIgnoreCase(status))
                .toList();
    }

    public Map<String, Object> stats(User user) {
        List<ThreatAlert> all = list(user, null, null, null);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("total", all.size());
        res.put("open", all.stream().filter(a -> a.getStatus() == AlertStatus.NEW || a.getStatus() == AlertStatus.IN_PROGRESS).count());
        res.put("byCategory", countBy(all, a -> a.getCategory().name()));
        res.put("bySeverity", countBy(all, a -> a.getSeverity().name()));
        res.put("byStatus", countBy(all, a -> a.getStatus().name()));
        res.put("averageRisk", Math.round(all.stream().mapToInt(ThreatAlert::getRiskScore).average().orElse(0)));
        return res;
    }

    @Transactional
    public ThreatAlert updateStatus(User user, Long id, AlertStatus status) {
        ThreatAlert a = findAccessible(user, id);
        if (a.isGlobal() && user.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Seul un administrateur peut modifier une alerte globale");
        }
        a.setStatus(status);
        a.setUpdatedAt(LocalDateTime.now());
        activity.log(user, "ALERT_UPDATE", "Alerte #" + id + " → " + status);
        return repo.save(a);
    }

    @Transactional
    public void delete(User user, Long id) {
        ThreatAlert a = findAccessible(user, id);
        if (a.isGlobal() && user.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Seul un administrateur peut supprimer une alerte globale");
        }
        repo.delete(a);
    }

    private ThreatAlert findAccessible(User user, Long id) {
        ThreatAlert a = repo.findById(id).orElseThrow(() -> ApiException.notFound("Alerte introuvable"));
        boolean visible = user.getRole() == Role.ADMIN || a.isGlobal() || a.getUser().getId().equals(user.getId());
        if (!visible) throw ApiException.notFound("Alerte introuvable");
        return a;
    }

    private static Map<String, Long> countBy(List<ThreatAlert> list, Function<ThreatAlert, String> key) {
        return list.stream().collect(Collectors.groupingBy(key, TreeMap::new, Collectors.counting()));
    }
}
