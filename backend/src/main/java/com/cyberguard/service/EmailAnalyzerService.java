package com.cyberguard.service;

import com.cyberguard.dto.AnalysisDtos.EmailAnalysisRequest;
import com.cyberguard.exception.ApiException;
import com.cyberguard.model.*;
import com.cyberguard.repository.EmailAnalysisRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyse heuristique des emails suspects (phishing, ingénierie sociale, pièces jointes dangereuses).
 * Chaque indicateur détecté ajoute des points au score de risque (0-100).
 */
@Service
public class EmailAnalyzerService {

    private static final Pattern URL_PATTERN = Pattern.compile("(https?://[^\\s\"'<>)]+|www\\.[^\\s\"'<>)]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[\\w.+-]+@([\\w-]+\\.)+[\\w-]{2,}");

    private static final List<String> URGENCY = List.of(
            "urgent", "immédiatement", "immediatement", "dans les 24", "dans les 48", "sous 24h", "dernier avertissement",
            "action requise", "expire", "suspendu", "suspension", "bloqué", "désactivé", "immediately",
            "act now", "account suspended", "verify now", "final notice");
    private static final List<String> CREDENTIALS = List.of(
            "mot de passe", "identifiant", "confirmez vos informations", "vérifiez votre compte", "verifiez votre compte",
            "mettre à jour vos informations", "code de sécurité", "password", "verify your account",
            "confirm your identity", "numéro de carte", "cryptogramme", "code pin", "iban");
    private static final List<String> MONEY = List.of(
            "virement", "paiement", "facture impayée", "remboursement", "vous avez gagné", "gagnant", "loterie", "héritage",
            "bitcoin", "carte cadeau", "gift card", "prize", "lottery", "wire transfer");
    private static final List<String> BRANDS = List.of(
            "paypal", "microsoft", "office 365", "apple", "amazon", "netflix", "impots", "impôts",
            "ameli", "la poste", "dhl", "chronopost", "colissimo", "facebook", "google", "orange");
    private static final List<String> DANGEROUS_EXT = List.of(
            ".exe", ".scr", ".js", ".vbs", ".bat", ".cmd", ".ps1", ".jar", ".hta", ".iso", ".docm", ".xlsm", ".zip", ".rar");
    private static final List<String> SHORTENERS = List.of("bit.ly", "tinyurl", "goo.gl", "t.co/", "ow.ly", "is.gd", "cutt.ly", "rb.gy");
    private static final List<String> FREE_MAIL = List.of("gmail.com", "yahoo.", "hotmail.", "outlook.com", "gmx.", "mail.ru", "proton");

    private final EmailAnalysisRepository repo;
    private final RecommendationService recommendations;
    private final ThreatAlertService alerts;
    private final ActivityService activity;

    public EmailAnalyzerService(EmailAnalysisRepository repo, RecommendationService recommendations,
                                ThreatAlertService alerts, ActivityService activity) {
        this.repo = repo;
        this.recommendations = recommendations;
        this.alerts = alerts;
        this.activity = activity;
    }

    @Transactional
    public EmailAnalysis analyze(User user, EmailAnalysisRequest req) {
        String sender = Optional.ofNullable(req.sender()).orElse("").trim();
        String subject = Optional.ofNullable(req.subject()).orElse("").trim();
        String body = req.body();
        String text = (subject + "\n" + body).toLowerCase(Locale.ROOT);

        int score = 0;
        List<String> indicators = new ArrayList<>();

        List<String> urgency = found(text, URGENCY);
        if (!urgency.isEmpty()) {
            score += Math.min(20, 8 * urgency.size());
            indicators.add("Langage d'urgence ou de menace : " + String.join(", ", urgency));
        }
        List<String> creds = found(text, CREDENTIALS);
        if (!creds.isEmpty()) {
            score += Math.min(25, 10 * creds.size());
            indicators.add("Demande d'identifiants, mot de passe ou données bancaires : " + String.join(", ", creds));
        }
        List<String> money = found(text, MONEY);
        if (!money.isEmpty()) {
            score += Math.min(15, 6 * money.size());
            indicators.add("Thème financier (paiement, virement, gain) : " + String.join(", ", money));
        }

        // Liens contenus dans le corps
        List<String> links = new ArrayList<>();
        Matcher m = URL_PATTERN.matcher(body);
        while (m.find() && links.size() < 50) links.add(m.group());
        if (!links.isEmpty()) {
            score += 5;
            for (String link : links) {
                String l = link.toLowerCase(Locale.ROOT);
                if (l.matches("https?://\\d{1,3}(\\.\\d{1,3}){3}.*")) {
                    score += 20;
                    indicators.add("Lien pointant vers une adresse IP brute : " + link);
                } else if (SHORTENERS.stream().anyMatch(l::contains)) {
                    score += 10;
                    indicators.add("Lien raccourci masquant la destination réelle : " + link);
                } else if (l.startsWith("http://")) {
                    score += 5;
                    indicators.add("Lien non sécurisé (HTTP) : " + link);
                }
            }
        }

        // Usurpation de marque : la marque est citée mais l'expéditeur n'appartient pas à son domaine
        String senderDomain = extractDomain(sender);
        List<String> brands = found(text, BRANDS);
        if (!brands.isEmpty() && senderDomain != null) {
            boolean mismatch = brands.stream()
                    .map(b -> b.replace(" ", "").replace("ô", "o"))
                    .noneMatch(senderDomain::contains);
            if (mismatch) {
                score += 15;
                indicators.add("Possible usurpation d'identité : mention de " + String.join(", ", brands)
                        + " mais domaine expéditeur « " + senderDomain + " »");
            }
            if (FREE_MAIL.stream().anyMatch(senderDomain::contains)) {
                score += 10;
                indicators.add("Organisation citée mais email envoyé depuis une messagerie gratuite (" + senderDomain + ")");
            }
        }
        if (senderDomain != null && senderDomain.matches(".*\\d{3,}.*|.*-.*-.*|.*\\.(xyz|top|click|ru|tk|ml|ga|cf|gq|zip)$")) {
            score += 10;
            indicators.add("Domaine expéditeur inhabituel : " + senderDomain);
        }
        if (!sender.isEmpty() && senderDomain == null) {
            score += 5;
            indicators.add("Adresse de l'expéditeur invalide");
        }

        // Pièces jointes dangereuses mentionnées
        List<String> exts = DANGEROUS_EXT.stream()
                .filter(e -> Pattern.compile("\\w" + Pattern.quote(e) + "\\b").matcher(text).find())
                .toList();
        if (!exts.isEmpty()) {
            score += 15;
            indicators.add("Mention de pièce jointe potentiellement dangereuse : " + String.join(", ", exts));
        }

        if (text.contains("cher client") || text.contains("dear customer") || text.contains("cher utilisateur")) {
            score += 5;
            indicators.add("Formule de politesse générique (« Cher client »)");
        }
        if (body.chars().filter(c -> c == '!').count() >= 3 || subject.matches(".*[A-Z]{6,}.*")) {
            score += 5;
            indicators.add("Mise en forme alarmiste (majuscules, points d'exclamation)");
        }

        score = Math.min(score, 100);
        RiskLevel level = RiskLevel.fromScore(score);
        String verdict = score >= 55 ? "PHISHING" : score >= 30 ? "SUSPICIOUS" : "SAFE";
        if (indicators.isEmpty()) indicators.add("Aucun indicateur de menace détecté");

        EmailAnalysis a = new EmailAnalysis();
        a.setUser(user);
        a.setSender(sender);
        a.setSubject(subject);
        a.setBody(body);
        a.setRiskScore(score);
        a.setRiskLevel(level);
        a.setVerdict(verdict);
        a.setIndicators(indicators);
        a.setExtractedLinks(links);
        a.setRecommendations(recommendations.forEmail(level, indicators));
        repo.save(a);

        activity.log(user, "EMAIL_ANALYSIS", "Analyse d'email « " + truncate(subject, 60) + " » : " + verdict + " (" + score + "/100)");
        if (level == RiskLevel.HIGH || level == RiskLevel.CRITICAL) {
            alerts.createForUser(user, "Email de phishing détecté",
                    "L'email « " + truncate(subject, 80) + " » de " + (sender.isEmpty() ? "expéditeur inconnu" : sender)
                            + " présente un score de risque de " + score + "/100.",
                    AttackCategory.PHISHING, level, score, "EMAIL_ANALYZER", "T1566");
        }
        return a;
    }

    public List<EmailAnalysis> history(User user) {
        return repo.findByUserOrderByCreatedAtDesc(user);
    }

    public EmailAnalysis get(User user, Long id) {
        return repo.findByIdAndUser(id, user).orElseThrow(() -> ApiException.notFound("Analyse introuvable"));
    }

    @Transactional
    public void delete(User user, Long id) {
        repo.delete(get(user, id));
    }

    private static List<String> found(String text, List<String> keywords) {
        return keywords.stream().filter(text::contains).distinct().toList();
    }

    private static String extractDomain(String sender) {
        Matcher m = EMAIL_PATTERN.matcher(sender);
        if (!m.find()) return null;
        String email = m.group();
        return email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
    }

    static String truncate(String s, int max) {
        if (s == null || s.isEmpty()) return "(sans objet)";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
