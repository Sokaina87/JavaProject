package com.cyberguard.service;

import com.cyberguard.exception.ApiException;
import com.cyberguard.model.*;
import com.cyberguard.repository.BlacklistedDomainRepository;
import com.cyberguard.repository.UrlCheckRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.IDN;
import java.net.URI;
import java.util.*;

/**
 * Vérification de la sécurité d'une URL : réputation (liste noire alimentée par PhishTank / sources
 * personnalisées) + analyse heuristique de la structure de l'URL.
 */
@Service
public class UrlCheckerService {

    private static final List<String> SUSPICIOUS_TLD = List.of(
            ".xyz", ".top", ".click", ".tk", ".ml", ".ga", ".cf", ".gq", ".zip", ".mov", ".country", ".kim", ".work", ".rest");
    private static final List<String> SHORTENERS = List.of("bit.ly", "tinyurl.com", "goo.gl", "t.co", "ow.ly", "is.gd", "cutt.ly", "rb.gy");
    private static final List<String> PHISHING_WORDS = List.of(
            "login", "signin", "sign-in", "verify", "verification", "secure", "account", "update", "confirm",
            "banking", "password", "webscr", "wallet", "connexion", "compte", "securite", "validation");
    private static final List<String> BRANDS = List.of(
            "paypal", "microsoft", "office365", "apple", "amazon", "netflix", "google", "facebook", "instagram",
            "ameli", "impots", "laposte", "dhl", "chronopost", "orange", "bnp", "creditagricole", "societegenerale");
    private static final List<String> TRUSTED = List.of(
            "google.com", "microsoft.com", "apple.com", "amazon.com", "amazon.fr", "github.com", "wikipedia.org",
            "gouv.fr", "paypal.com", "netflix.com", "facebook.com", "linkedin.com", "youtube.com", "mitre.org", "nist.gov");

    private final UrlCheckRepository repo;
    private final BlacklistedDomainRepository blacklist;
    private final RecommendationService recommendations;
    private final ThreatAlertService alerts;
    private final ActivityService activity;

    public UrlCheckerService(UrlCheckRepository repo, BlacklistedDomainRepository blacklist,
                             RecommendationService recommendations, ThreatAlertService alerts, ActivityService activity) {
        this.repo = repo;
        this.blacklist = blacklist;
        this.recommendations = recommendations;
        this.alerts = alerts;
        this.activity = activity;
    }

    @Transactional
    public UrlCheck check(User user, String rawUrl) {
        String original = rawUrl.trim();
        String url = original.matches("(?i)^[a-z][a-z0-9+.-]*://.*") ? original : "http://" + original;

        URI uri;
        try {
            uri = URI.create(url.replace(" ", "%20"));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("URL invalide");
        }
        String rawHost = uri.getHost();
        if (rawHost == null || rawHost.isBlank()) throw ApiException.badRequest("URL invalide : nom d'hôte introuvable");
        final String host = rawHost.toLowerCase(Locale.ROOT);
        String lower = url.toLowerCase(Locale.ROOT);

        int score = 0;
        List<String> indicators = new ArrayList<>();
        boolean https = "https".equalsIgnoreCase(uri.getScheme());

        // 1) Réputation
        String reputation = "UNKNOWN";
        String reputationSource = "Analyse heuristique";
        Optional<BlacklistedDomain> bl = findInBlacklist(host);
        if (bl.isPresent()) {
            score += 70;
            reputation = "BLACKLISTED";
            reputationSource = bl.get().getSource();
            indicators.add("Domaine présent sur la liste noire " + bl.get().getSource()
                    + (bl.get().getThreatType() != null ? " (" + bl.get().getThreatType() + ")" : ""));
        } else if (isTrusted(host)) {
            reputation = "CLEAN";
            reputationSource = "Liste de domaines de confiance";
        }

        // 2) Heuristiques sur la structure
        if (!https) { score += 10; indicators.add("Connexion non chiffrée (HTTP au lieu de HTTPS)"); }
        if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}")) { score += 25; indicators.add("Adresse IP utilisée à la place d'un nom de domaine"); }
        if (original.contains("@")) { score += 20; indicators.add("Présence du caractère « @ » (masquage de la destination réelle)"); }
        if (host.startsWith("xn--") || host.contains(".xn--")) {
            score += 25;
            indicators.add("Nom de domaine internationalisé (punycode) — possible attaque homographe : " + IDN.toUnicode(host));
        }
        if (url.length() > 100) { score += 10; indicators.add("URL anormalement longue (" + url.length() + " caractères)"); }
        long dots = host.chars().filter(c -> c == '.').count();
        if (dots >= 4) { score += 15; indicators.add("Nombre élevé de sous-domaines (" + dots + ")"); }
        long hyphens = host.chars().filter(c -> c == '-').count();
        if (hyphens >= 2) { score += 10; indicators.add("Nom de domaine contenant de nombreux tirets"); }
        if (SUSPICIOUS_TLD.stream().anyMatch(host::endsWith)) {
            score += 15; indicators.add("Extension de domaine fréquemment utilisée par les attaquants");
        }
        if (SHORTENERS.stream().anyMatch(s -> host.equals(s) || host.endsWith("." + s))) {
            score += 15; indicators.add("Service de raccourcissement d'URL (destination masquée)");
        }
        if (reputation.equals("UNKNOWN")) {
            List<String> words = PHISHING_WORDS.stream().filter(lower::contains).toList();
            if (!words.isEmpty()) {
                score += Math.min(20, 7 * words.size());
                indicators.add("Mots-clés typiques du phishing : " + String.join(", ", words));
            }
            List<String> brands = BRANDS.stream().filter(host::contains).toList();
            if (!brands.isEmpty()) {
                score += 25;
                indicators.add("Nom de marque (" + String.join(", ", brands) + ") dans un domaine qui n'est pas officiel");
            }
        }
        if (uri.getPort() != -1 && uri.getPort() != 80 && uri.getPort() != 443) {
            score += 10; indicators.add("Port non standard utilisé (" + uri.getPort() + ")");
        }
        if (lower.matches(".*\\.(exe|scr|apk|msi|bat|js|vbs|jar)(\\?.*)?$")) {
            score += 20; indicators.add("Lien de téléchargement direct d'un fichier exécutable");
        }

        if (reputation.equals("CLEAN")) score = Math.max(0, score - 30);
        score = Math.min(score, 100);
        RiskLevel level = RiskLevel.fromScore(score);
        String verdict = score >= 55 ? "MALICIOUS" : score >= 30 ? "SUSPICIOUS" : "SAFE";
        if (indicators.isEmpty()) indicators.add("Aucun indicateur de risque détecté");

        UrlCheck c = new UrlCheck();
        c.setUser(user);
        c.setUrl(original);
        c.setDomain(host);
        c.setHttps(https);
        c.setRiskScore(score);
        c.setRiskLevel(level);
        c.setVerdict(verdict);
        c.setReputation(reputation);
        c.setReputationSource(reputationSource);
        c.setIndicators(indicators);
        c.setRecommendations(recommendations.forUrl(level, https, reputation.equals("BLACKLISTED")));
        repo.save(c);

        activity.log(user, "URL_CHECK", "Vérification de " + host + " : " + verdict + " (" + score + "/100)");
        if (level == RiskLevel.HIGH || level == RiskLevel.CRITICAL) {
            alerts.createForUser(user, "URL malveillante détectée",
                    "L'URL " + EmailAnalyzerService.truncate(original, 120) + " présente un score de risque de " + score + "/100.",
                    AttackCategory.SUSPICIOUS_URL, level, score, "URL_CHECKER", "T1204");
        }
        return c;
    }

    /** Vérifie l'hôte et ses domaines parents (a.b.evil.com → b.evil.com → evil.com). */
    private Optional<BlacklistedDomain> findInBlacklist(String host) {
        String h = host;
        while (h.contains(".")) {
            Optional<BlacklistedDomain> r = blacklist.findByDomainIgnoreCase(h);
            if (r.isPresent()) return r;
            h = h.substring(h.indexOf('.') + 1);
        }
        return Optional.empty();
    }

    private static boolean isTrusted(String host) {
        return TRUSTED.stream().anyMatch(t -> host.equals(t) || host.endsWith("." + t));
    }

    public List<UrlCheck> history(User user) {
        return repo.findByUserOrderByCreatedAtDesc(user);
    }

    public UrlCheck get(User user, Long id) {
        return repo.findByIdAndUser(id, user).orElseThrow(() -> ApiException.notFound("Vérification introuvable"));
    }

    @Transactional
    public void delete(User user, Long id) {
        repo.delete(get(user, id));
    }
}
