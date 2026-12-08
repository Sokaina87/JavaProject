package com.cyberguard.dto;

import com.cyberguard.model.RiskLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class RecommendationDtos {
    private RecommendationDtos() {}

    /**
     * Une recommandation personnalisée.
     * @param key        identifiant stable (sert à mémoriser « appliquée » / « ignorée »)
     * @param category   ACCOUNT, BEHAVIOR, THREAT, VULNERABILITY, DEFENSE, TREND
     * @param priority   0–100 : plus c'est haut, plus c'est urgent
     * @param reason     « Pourquoi cette recommandation ? » — explication du moteur
     * @param autoResolve vrai si elle disparaît d'elle-même une fois la condition corrigée
     * @param status     ACTIVE, DONE ou DISMISSED
     */
    public record Recommendation(String key, String category, String title, String description, String reason,
                                 int priority, RiskLevel level, List<String> actions, String link,
                                 Map<String, String> linkParams, String icon, String source,
                                 boolean autoResolve, String status, LocalDateTime decidedAt) {
        public Recommendation withStatus(String newStatus, LocalDateTime when) {
            return new Recommendation(key, category, title, description, reason, priority, level, actions, link,
                    linkParams, icon, source, autoResolve, newStatus, when);
        }
    }

    public record RecommendationReport(int protectionIndex, int completionRate,
                                       List<Recommendation> active, List<Recommendation> history,
                                       Map<String, Long> byCategory, List<String> technologies,
                                       List<String> suggestedTechnologies, LocalDateTime generatedAt) {}

    public record FeedbackRequest(@NotBlank String status) {}

    public record TechnologiesRequest(@Size(max = 30) List<@NotBlank @Size(max = 60) String> technologies) {}

    public record TopRecommendation(String key, String title, String category, long users) {}

    public record AdminRecommendationStats(long usersAnalyzed, long activeTotal, long applied, long dismissed,
                                           int adoptionRate, Map<String, Long> byCategory,
                                           List<TopRecommendation> top) {}
}
