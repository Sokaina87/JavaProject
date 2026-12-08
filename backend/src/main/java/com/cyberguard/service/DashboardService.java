package com.cyberguard.service;

import com.cyberguard.dto.UserDto;
import com.cyberguard.model.*;
import com.cyberguard.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DashboardService {
    private static final List<RiskLevel> DANGEROUS = List.of(RiskLevel.HIGH, RiskLevel.CRITICAL);
    private static final List<String> ADMIN_FEED_TYPES = List.of("ADMIN_ACTION", "DATA_SYNC", "SECURITY", "REGISTER");

    private final EmailAnalysisRepository emails;
    private final UrlCheckRepository urls;
    private final ThreatAlertRepository alerts;
    private final VulnerabilityRepository vulns;
    private final UserRepository users;
    private final DataSourceRepository sources;
    private final ActivityLogRepository logs;
    private final MitreTechniqueRepository techniques;
    private final BlacklistedDomainRepository blacklist;
    private final ProfileService profile;

    public DashboardService(EmailAnalysisRepository emails, UrlCheckRepository urls, ThreatAlertRepository alerts,
                            VulnerabilityRepository vulns, UserRepository users, DataSourceRepository sources,
                            ActivityLogRepository logs, MitreTechniqueRepository techniques,
                            BlacklistedDomainRepository blacklist, ProfileService profile) {
        this.emails = emails;
        this.urls = urls;
        this.alerts = alerts;
        this.vulns = vulns;
        this.users = users;
        this.sources = sources;
        this.logs = logs;
        this.techniques = techniques;
        this.blacklist = blacklist;
        this.profile = profile;
    }

    /** Tableau de bord client : statistiques générales, niveau de sécurité, activités récentes. */
    public Map<String, Object> client(User u) {
        long emailCount = emails.countByUser(u);
        long urlCount = urls.countByUser(u);
        long threats = emails.countByUserAndRiskLevelIn(u, DANGEROUS) + urls.countByUserAndRiskLevelIn(u, DANGEROUS);
        List<ThreatAlert> myAlerts = alerts.findVisibleTo(u);
        long openAlerts = myAlerts.stream()
                .filter(a -> a.getStatus() == AlertStatus.NEW || a.getStatus() == AlertStatus.IN_PROGRESS).count();
        // Seules les alertes propres au client (pas les alertes globales d'information) pénalisent son niveau
        List<ThreatAlert> ownOpen = myAlerts.stream()
                .filter(a -> !a.isGlobal())
                .filter(a -> a.getStatus() == AlertStatus.NEW || a.getStatus() == AlertStatus.IN_PROGRESS).toList();
        long criticalOpen = ownOpen.stream().filter(a -> a.getSeverity() == RiskLevel.CRITICAL).count();

        // Niveau de sécurité : part sécurité du compte (60 %) + exposition aux menaces (40 %)
        int accountScore = (int) profile.securityOverview(u).get("score");
        int exposure = (int) Math.max(0, 100 - ownOpen.size() * 8 - criticalOpen * 12);
        int securityScore = (int) Math.round(accountScore * 0.6 + exposure * 0.4);
        String securityLevel = securityScore >= 80 ? "EXCELLENT" : securityScore >= 60 ? "BON" : securityScore >= 40 ? "MOYEN" : "FAIBLE";

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("emailsAnalyzed", emailCount);
        stats.put("urlsChecked", urlCount);
        stats.put("threatsDetected", threats);
        stats.put("openAlerts", openAlerts);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", UserDto.from(u));
        res.put("stats", stats);
        res.put("securityScore", securityScore);
        res.put("securityLevel", securityLevel);
        res.put("accountScore", accountScore);
        res.put("riskDistribution", riskDistribution(u));
        res.put("weeklyActivity", weeklyActivity(u));
        res.put("recentActivities", logs.findTop10ByUserOrderByCreatedAtDesc(u));
        res.put("latestAlerts", myAlerts.stream().limit(5).toList());
        res.put("latestCriticalCves", vulns.findTop5ByOrderByPublishedDateDesc());
        return res;
    }

    private Map<String, Long> riskDistribution(User u) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (RiskLevel l : RiskLevel.values()) m.put(l.name(), 0L);
        emails.findByUserOrderByCreatedAtDesc(u).forEach(e -> m.merge(e.getRiskLevel().name(), 1L, Long::sum));
        urls.findByUserOrderByCreatedAtDesc(u).forEach(c -> m.merge(c.getRiskLevel().name(), 1L, Long::sum));
        return m;
    }

    private List<Map<String, Object>> weeklyActivity(User u) {
        LocalDate today = LocalDate.now();
        List<EmailAnalysis> e = emails.findByUserOrderByCreatedAtDesc(u);
        List<UrlCheck> c = urls.findByUserOrderByCreatedAtDesc(u);
        List<Map<String, Object>> days = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString());
            m.put("emails", e.stream().filter(x -> x.getCreatedAt().toLocalDate().equals(d)).count());
            m.put("urls", c.stream().filter(x -> x.getCreatedAt().toLocalDate().equals(d)).count());
            days.add(m);
        }
        return days;
    }

    /** Tableau de bord administrateur : supervision globale de la plateforme. */
    public Map<String, Object> admin() {
        LocalDateTime weekAgo = LocalDateTime.now().minusDays(7);
        Map<String, Object> usersStats = new LinkedHashMap<>();
        usersStats.put("total", users.count());
        usersStats.put("clients", users.countByRole(Role.CLIENT));
        usersStats.put("admins", users.countByRole(Role.ADMIN));
        usersStats.put("active", users.countByEnabled(true));
        usersStats.put("disabled", users.countByEnabled(false));
        usersStats.put("newThisWeek", users.countByCreatedAtAfter(weekAgo));

        Map<String, Object> analyses = new LinkedHashMap<>();
        analyses.put("emailsTotal", emails.count());
        analyses.put("urlsTotal", urls.count());
        analyses.put("emailsThisWeek", emails.countByCreatedAtAfter(weekAgo));
        analyses.put("urlsThisWeek", urls.countByCreatedAtAfter(weekAgo));
        analyses.put("threatsDetected", emails.countByRiskLevelIn(DANGEROUS) + urls.countByRiskLevelIn(DANGEROUS));

        Map<String, Object> alertStats = new LinkedHashMap<>();
        alertStats.put("total", alerts.count());
        alertStats.put("new", alerts.countByStatus(AlertStatus.NEW));
        alertStats.put("inProgress", alerts.countByStatus(AlertStatus.IN_PROGRESS));
        alertStats.put("resolved", alerts.countByStatus(AlertStatus.RESOLVED));
        alertStats.put("critical", alerts.countBySeverity(RiskLevel.CRITICAL));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("vulnerabilities", vulns.count());
        data.put("criticalVulnerabilities", vulns.countBySeverity(RiskLevel.CRITICAL));
        data.put("mitreTechniques", techniques.count());
        data.put("blacklistedDomains", blacklist.count());
        data.put("sourcesActive", sources.countByEnabled(true));
        data.put("sourcesTotal", sources.count());

        List<Map<String, Object>> daily = new ArrayList<>();
        List<EmailAnalysis> e = emails.findByCreatedAtAfter(weekAgo);
        List<UrlCheck> c = urls.findByCreatedAtAfter(weekAgo);
        for (int i = 6; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString());
            m.put("emails", e.stream().filter(x -> x.getCreatedAt().toLocalDate().equals(d)).count());
            m.put("urls", c.stream().filter(x -> x.getCreatedAt().toLocalDate().equals(d)).count());
            m.put("logins", logs.countByTypeAndCreatedAtBetween("LOGIN", d.atStartOfDay(), d.plusDays(1).atStartOfDay()));
            daily.add(m);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("users", usersStats);
        res.put("analyses", analyses);
        res.put("alerts", alertStats);
        res.put("data", data);
        res.put("dailyActivity", daily);
        res.put("sources", sources.findAllByOrderByIdAsc());
        res.put("recentActivities", logs.findTop20ByOrderByCreatedAtDesc());
        res.put("adminEvents", logs.findTop15ByTypeInOrderByCreatedAtDesc(ADMIN_FEED_TYPES));
        return res;
    }
}
