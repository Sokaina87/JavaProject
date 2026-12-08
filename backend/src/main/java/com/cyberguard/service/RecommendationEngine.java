package com.cyberguard.service;

import com.cyberguard.dto.RecommendationDtos.*;
import com.cyberguard.exception.ApiException;
import com.cyberguard.model.*;
import com.cyberguard.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Système de recommandation personnalisé.
 *
 * <p>Approche hybride, entièrement explicable (chaque recommandation porte sa raison) :</p>
 * <ol>
 *   <li><b>Règles sur le profil</b> — hygiène du compte (2FA, mot de passe, notifications) ;</li>
 *   <li><b>Comportement</b> — ce que révèlent les emails et URLs analysés par l'utilisateur ;</li>
 *   <li><b>Menaces</b> — alertes ouvertes, regroupées par catégorie d'attaque ;</li>
 *   <li><b>Filtrage par contenu</b> — CVE de la base NVD qui correspondent aux technologies déclarées ;</li>
 *   <li><b>Connaissances MITRE ATT&amp;CK</b> — mesures de protection des techniques liées aux menaces rencontrées ;</li>
 *   <li><b>Filtrage collaboratif (tendances)</b> — menaces qui touchent actuellement les autres utilisateurs.</li>
 * </ol>
 * <p>Chaque candidat reçoit une priorité 0–100. Les retours de l'utilisateur (appliquée / ignorée)
 * sont mémorisés et retirent la recommandation de la liste active.</p>
 */
@Service
public class RecommendationEngine {

    private static final int MAX_CVE = 6;
    private static final List<AlertStatus> OPEN = List.of(AlertStatus.NEW, AlertStatus.IN_PROGRESS);
    private static final Map<String, Integer> CATEGORY_ORDER = Map.of(
            "ACCOUNT", 0, "THREAT", 1, "VULNERABILITY", 2, "BEHAVIOR", 3, "DEFENSE", 4, "TREND", 5);

    /** Catégorie d'attaque → technique MITRE ATT&CK la plus représentative. */
    private static final Map<AttackCategory, String> TECHNIQUE_FOR = Map.of(
            AttackCategory.PHISHING, "T1566",
            AttackCategory.SOCIAL_ENGINEERING, "T1566",
            AttackCategory.SUSPICIOUS_URL, "T1204",
            AttackCategory.MALWARE, "T1204",
            AttackCategory.BRUTE_FORCE, "T1110",
            AttackCategory.RANSOMWARE, "T1486",
            AttackCategory.VULNERABILITY_EXPLOIT, "T1190",
            AttackCategory.DATA_LEAK, "T1567",
            AttackCategory.DDOS, "T1498");

    private static final Map<AttackCategory, String> CATEGORY_FR = Map.of(
            AttackCategory.PHISHING, "Phishing",
            AttackCategory.MALWARE, "Malware",
            AttackCategory.RANSOMWARE, "Ransomware",
            AttackCategory.DDOS, "Déni de service",
            AttackCategory.BRUTE_FORCE, "Force brute",
            AttackCategory.DATA_LEAK, "Fuite de données",
            AttackCategory.VULNERABILITY_EXPLOIT, "Exploitation de vulnérabilité",
            AttackCategory.SUSPICIOUS_URL, "URL suspecte",
            AttackCategory.SOCIAL_ENGINEERING, "Ingénierie sociale");

    public static final List<String> SUGGESTED_TECHNOLOGIES = List.of(
            "windows", "microsoft exchange", "microsoft office", "linux", "apache", "nginx", "wordpress",
            "chrome", "firefox", "fortinet", "cisco", "vmware", "android", "ios", "openssl", "java");

    private final EmailAnalysisRepository emails;
    private final UrlCheckRepository urls;
    private final ThreatAlertRepository alerts;
    private final VulnerabilityRepository vulns;
    private final MitreTechniqueRepository techniques;
    private final RecommendationFeedbackRepository feedbacks;
    private final UserRepository users;
    private final RecommendationService advice;
    private final ActivityService activity;

    public RecommendationEngine(EmailAnalysisRepository emails, UrlCheckRepository urls, ThreatAlertRepository alerts,
                                VulnerabilityRepository vulns, MitreTechniqueRepository techniques,
                                RecommendationFeedbackRepository feedbacks, UserRepository users,
                                RecommendationService advice, ActivityService activity) {
        this.emails = emails;
        this.urls = urls;
        this.alerts = alerts;
        this.vulns = vulns;
        this.techniques = techniques;
        this.feedbacks = feedbacks;
        this.users = users;
        this.advice = advice;
        this.activity = activity;
    }

    // =====================================================================================
    // API publique
    // =====================================================================================

    @Transactional(readOnly = true)
    public RecommendationReport report(User user) {
        List<Recommendation> candidates = generate(user);
        Map<String, RecommendationFeedback> fb = feedbacks.findByUser(user).stream()
                .collect(Collectors.toMap(RecommendationFeedback::getRecKey, Function.identity(), (a, b) -> a));

        List<Recommendation> active = new ArrayList<>();
        List<Recommendation> history = new ArrayList<>();
        for (Recommendation r : candidates) {
            RecommendationFeedback f = fb.remove(r.key());
            if (f == null) active.add(r);
            else history.add(r.withStatus(f.getStatus().name(), f.getCreatedAt()));
        }
        // Retours sur des recommandations qui ne sont plus générées (menace traitée, CVE corrigée…)
        fb.values().forEach(f -> history.add(new Recommendation(f.getRecKey(), f.getCategory(), f.getTitle(), null,
                null, 0, RiskLevel.LOW, List.of(), null, Map.of(), iconFor(f.getCategory()), null, false,
                f.getStatus().name(), f.getCreatedAt())));

        active.sort(Comparator.comparingInt(Recommendation::priority).reversed()
                .thenComparing(r -> CATEGORY_ORDER.getOrDefault(r.category(), 9)));
        history.sort(Comparator.comparing(Recommendation::decidedAt, Comparator.nullsLast(Comparator.reverseOrder())));

        Map<String, Long> byCategory = new LinkedHashMap<>();
        CATEGORY_ORDER.entrySet().stream().sorted(Map.Entry.comparingByValue())
                .forEach(e -> byCategory.put(e.getKey(), active.stream().filter(r -> r.category().equals(e.getKey())).count()));

        long done = history.stream().filter(r -> "DONE".equals(r.status())).count();
        int completionRate = (active.size() + done) == 0 ? 100 : (int) Math.round(100.0 * done / (active.size() + done));

        return new RecommendationReport(protectionIndex(active), completionRate, active, history, byCategory,
                user.getTechnologies(), SUGGESTED_TECHNOLOGIES, LocalDateTime.now());
    }

    /** Les recommandations actives les plus prioritaires (tableau de bord, chatbot). */
    @Transactional(readOnly = true)
    public List<Recommendation> top(User user, int n) {
        return report(user).active().stream().limit(n).toList();
    }

    @Transactional
    public RecommendationReport feedback(User user, String key, String status) {
        RecommendationFeedback.Status st;
        try {
            st = RecommendationFeedback.Status.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Statut invalide : DONE ou DISMISSED attendu");
        }
        Recommendation rec = generate(user).stream().filter(r -> r.key().equals(key)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Recommandation introuvable ou déjà résolue"));
        if (rec.autoResolve() && st == RecommendationFeedback.Status.DONE) {
            throw ApiException.badRequest("Cette recommandation se valide automatiquement une fois la correction faite.");
        }
        RecommendationFeedback f = feedbacks.findByUserAndRecKey(user, key)
                .orElseGet(() -> new RecommendationFeedback(user, key, rec.category(), rec.title(), st));
        f.setStatus(st);
        f.setCreatedAt(LocalDateTime.now());
        feedbacks.save(f);
        activity.log(user, "RECOMMENDATION",
                (st == RecommendationFeedback.Status.DONE ? "Recommandation appliquée : " : "Recommandation ignorée : ") + rec.title());
        return report(user);
    }

    @Transactional
    public RecommendationReport restore(User user, String key) {
        feedbacks.findByUserAndRecKey(user, key).ifPresent(feedbacks::delete);
        return report(user);
    }

    @Transactional
    public RecommendationReport updateTechnologies(User user, List<String> technologies) {
        List<String> clean = technologies == null ? List.of() : technologies.stream()
                .map(t -> t.trim().toLowerCase(Locale.ROOT))
                .filter(t -> t.length() >= 2)
                .distinct().limit(30).toList();
        user.getTechnologies().clear();
        user.getTechnologies().addAll(clean);
        users.save(user);
        activity.log(user, "PROFILE_UPDATE", "Technologies déclarées : " + (clean.isEmpty() ? "aucune" : String.join(", ", clean)));
        return report(user);
    }

    /** Vue d'ensemble pour l'administrateur : recommandations les plus fréquentes chez les clients. */
    @Transactional(readOnly = true)
    public AdminRecommendationStats adminStats() {
        List<User> clients = users.findAll().stream().filter(u -> u.getRole() == Role.CLIENT && u.isEnabled()).toList();
        Map<String, Long> byCategory = new LinkedHashMap<>();
        CATEGORY_ORDER.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(e -> byCategory.put(e.getKey(), 0L));
        Map<String, TopRecommendation> top = new HashMap<>();
        long activeTotal = 0;
        for (User u : clients) {
            for (Recommendation r : report(u).active()) {
                activeTotal++;
                byCategory.merge(r.category(), 1L, Long::sum);
                // Clé générique : on regroupe les alertes / CVE par catégorie pour comparer les utilisateurs
                String groupKey = r.category().equals("THREAT") ? r.key().replaceAll("-\\d+$", "") : r.key();
                top.merge(groupKey, new TopRecommendation(groupKey, r.title().replaceAll("\\d+ alerte\\(s\\)", "les alertes"), r.category(), 1),
                        (a, b) -> new TopRecommendation(a.key(), a.title(), a.category(), a.users() + 1));
            }
        }
        long applied = feedbacks.countByStatus(RecommendationFeedback.Status.DONE);
        long dismissed = feedbacks.countByStatus(RecommendationFeedback.Status.DISMISSED);
        int adoption = (applied + dismissed) == 0 ? 0 : (int) Math.round(100.0 * applied / (applied + dismissed));
        List<TopRecommendation> topList = top.values().stream()
                .sorted(Comparator.comparingLong(TopRecommendation::users).reversed().thenComparing(TopRecommendation::title))
                .limit(8).toList();
        return new AdminRecommendationStats(clients.size(), activeTotal, applied, dismissed, adoption, byCategory, topList);
    }

    // =====================================================================================
    // Génération des candidats
    // =====================================================================================

    List<Recommendation> generate(User user) {
        List<Recommendation> out = new ArrayList<>();
        // Catégories d'attaque rencontrées par l'utilisateur (avec un poids) → alimente MITRE et tendances
        Map<AttackCategory, Integer> exposure = new EnumMap<>(AttackCategory.class);

        accountRules(user, out);
        behavior(user, out, exposure);
        Set<AttackCategory> openCategories = threats(user, out, exposure);
        vulnerabilities(user, out, exposure);
        defense(out, exposure);
        trends(user, out, exposure, openCategories);
        return out;
    }

    // ---- 1. Hygiène du compte -------------------------------------------------------------
    private void accountRules(User user, List<Recommendation> out) {
        if (!user.isTwoFactorEnabled()) {
            out.add(rec("account-2fa", "ACCOUNT", "Activer la double authentification (2FA)",
                    "La 2FA bloque plus de 99 % des prises de contrôle de compte, même si votre mot de passe a fuité.",
                    "La double authentification n'est pas activée sur votre compte.",
                    user.getRole() == Role.ADMIN ? 95 : 85,
                    List.of("Ouvrez Mon profil › Sécurité.", "Activez la double authentification.",
                            "Conservez vos codes de secours dans un gestionnaire de mots de passe."),
                    "/profile", Map.of(), "fingerprint", "Profil", true));
        }
        LocalDateTime pwd = user.getPasswordChangedAt() != null ? user.getPasswordChangedAt() : user.getCreatedAt();
        long days = pwd == null ? 0 : ChronoUnit.DAYS.between(pwd, LocalDateTime.now());
        if (days >= 90) {
            out.add(rec("account-password-age", "ACCOUNT", "Renouveler votre mot de passe",
                    "Un mot de passe ancien a plus de chances d'avoir été exposé dans une fuite de données.",
                    "Votre mot de passe n'a pas été changé depuis " + days + " jours.",
                    Math.min(75, 45 + (int) (days / 30) * 3),
                    List.of("Choisissez une phrase de passe longue (14 caractères et plus).",
                            "N'utilisez ce mot de passe sur aucun autre site.",
                            "Utilisez un gestionnaire de mots de passe."),
                    "/profile", Map.of(), "key", "Profil", true));
        }
        if (!user.isAlertNotifications()) {
            out.add(rec("account-alert-notifications", "ACCOUNT", "Réactiver les notifications d'alerte",
                    "Sans notification, une menace critique peut rester plusieurs jours sans réaction.",
                    "Les notifications d'alerte sont désactivées dans vos préférences.",
                    35, List.of("Ouvrez Mon profil › Préférences.", "Activez « Notifications d'alerte »."),
                    "/profile", Map.of(), "bell", "Profil", true));
        }
        if (user.getTechnologies().isEmpty()) {
            out.add(rec("account-technologies", "ACCOUNT", "Déclarer les technologies que vous utilisez",
                    "CyberGuard pourra alors vous recommander les CVE qui concernent réellement votre parc.",
                    "Aucune technologie n'est déclarée : la veille de vulnérabilités ne peut pas être ciblée.",
                    50, List.of("Ajoutez vos systèmes et logiciels dans « Mon parc technologique » ci-dessus.",
                            "Exemples : windows, apache, wordpress, fortinet."),
                    "/recommendations", Map.of(), "cpu", "Profil", true));
        }
    }

    // ---- 2. Comportement : analyses récentes ---------------------------------------------
    private void behavior(User user, List<Recommendation> out, Map<AttackCategory, Integer> exposure) {
        LocalDateTime since = LocalDateTime.now().minusDays(30);
        List<EmailAnalysis> mails = emails.findByUserOrderByCreatedAtDesc(user).stream()
                .filter(e -> e.getCreatedAt().isAfter(since)).toList();
        List<UrlCheck> links = urls.findByUserOrderByCreatedAtDesc(user).stream()
                .filter(u -> u.getCreatedAt().isAfter(since)).toList();

        List<EmailAnalysis> phishing = mails.stream().filter(e -> !"SAFE".equals(e.getVerdict())).toList();
        if (!phishing.isEmpty()) {
            exposure.merge(AttackCategory.PHISHING, phishing.size() * 2, Integer::sum);
            out.add(rec("behavior-phishing-training", "BEHAVIOR", "Renforcer votre vigilance face au phishing",
                    "Vous êtes ciblé par des emails frauduleux : quelques réflexes suffisent à déjouer la grande majorité des tentatives.",
                    phishing.size() + " email(s) suspect(s) ou frauduleux analysé(s) ces 30 derniers jours, dont « "
                            + truncate(phishing.get(0).getSubject(), 60) + " ».",
                    Math.min(85, 50 + phishing.size() * 8),
                    List.of("Vérifiez l'adresse réelle de l'expéditeur, pas seulement le nom affiché.",
                            "Survolez chaque lien avant de cliquer et comparez le domaine au site officiel.",
                            "Méfiez-vous de l'urgence (« sous 24 h », « compte suspendu »).",
                            "Signalez les emails frauduleux sur signal-spam.fr."),
                    "/email-analyzer", Map.of(), "fish", "Vos analyses", false));
        }
        if (indicatorMatch(phishing, "mot de passe", "identifiant", "connexion", "credential")) {
            out.add(rec("behavior-credentials", "BEHAVIOR", "Sécuriser les identifiants potentiellement exposés",
                    "Les emails reçus cherchaient à voler des identifiants. Si l'un d'eux a été saisi, il doit être considéré comme compromis.",
                    "Des emails analysés demandaient vos identifiants ou un mot de passe.",
                    80, List.of("Changez le mot de passe des comptes concernés depuis le site officiel.",
                            "Activez la double authentification partout où c'est possible.",
                            "Vérifiez l'historique de connexion de vos comptes sensibles."),
                    "/profile", Map.of(), "lock", "Vos analyses", false));
        }
        if (indicatorMatch(phishing, "paiement", "virement", "facture", "bancaire")) {
            out.add(rec("behavior-payment-fraud", "BEHAVIOR", "Mettre en place une double validation des paiements",
                    "La fraude au faux fournisseur ou au président repose sur des demandes de paiement urgentes.",
                    "Des emails analysés contenaient des demandes de paiement ou de virement.",
                    68, List.of("Confirmez toute demande de virement par téléphone, à un numéro connu.",
                            "Exigez deux validations pour tout changement de RIB fournisseur.",
                            "Sensibilisez les équipes comptables à ce scénario."),
                    "/email-analyzer", Map.of(), "alert-triangle", "Vos analyses", false));
        }
        if (indicatorMatch(phishing, "pièce jointe", "piece jointe", "attachment", ".exe", "macro")) {
            exposure.merge(AttackCategory.MALWARE, 2, Integer::sum);
        }

        List<UrlCheck> dangerous = links.stream().filter(u -> !"SAFE".equals(u.getVerdict())).toList();
        if (!dangerous.isEmpty()) {
            exposure.merge(AttackCategory.SUSPICIOUS_URL, dangerous.size() * 2, Integer::sum);
            String domains = dangerous.stream().map(UrlCheck::getDomain).filter(Objects::nonNull).distinct().limit(3)
                    .collect(Collectors.joining(", "));
            out.add(rec("behavior-url-filtering", "BEHAVIOR", "Filtrer les sites malveillants avant qu'ils ne s'ouvrent",
                    "Un filtrage DNS et la protection du navigateur bloquent automatiquement les domaines malveillants connus.",
                    dangerous.size() + " lien(s) dangereux vérifié(s) ces 30 derniers jours (" + domains + ").",
                    Math.min(80, 45 + dangerous.size() * 8),
                    List.of("Activez la navigation sécurisée renforcée de votre navigateur.",
                            "Utilisez un résolveur DNS filtrant (ex. Quad9 9.9.9.9) ou celui de votre entreprise.",
                            "Bloquez les domaines identifiés sur votre proxy ou pare-feu."),
                    "/url-checker", Map.of(), "globe", "Vos analyses", false));
        }
        long noHttps = links.stream().filter(u -> !u.isHttps()).count();
        if (noHttps >= 2) {
            out.add(rec("behavior-https", "BEHAVIOR", "Privilégier les sites chiffrés (HTTPS)",
                    "Sur un site HTTP, tout ce que vous saisissez circule en clair et peut être intercepté.",
                    noHttps + " lien(s) vérifié(s) n'utilisaient pas HTTPS.",
                    35, List.of("Activez le mode « HTTPS uniquement » de votre navigateur.",
                            "Ne saisissez jamais d'identifiants sur une page non chiffrée."),
                    "/url-checker", Map.of(), "lock", "Vos analyses", false));
        }
    }

    // ---- 3. Menaces : alertes ouvertes ----------------------------------------------------
    private Set<AttackCategory> threats(User user, List<Recommendation> out, Map<AttackCategory, Integer> exposure) {
        Map<AttackCategory, List<ThreatAlert>> open = alerts.findVisibleTo(user).stream()
                .filter(a -> OPEN.contains(a.getStatus()) && a.getCategory() != null)
                .collect(Collectors.groupingBy(ThreatAlert::getCategory, () -> new EnumMap<>(AttackCategory.class), Collectors.toList()));

        open.forEach((cat, list) -> {
            long own = list.stream().filter(a -> !a.isGlobal()).count();
            if (own > 0) exposure.merge(cat, (int) own * 3, Integer::sum);
            int maxRisk = list.stream().mapToInt(ThreatAlert::getRiskScore).max().orElse(0);
            long newest = list.stream().mapToLong(ThreatAlert::getId).max().orElse(0);
            // Les alertes personnelles pèsent plus lourd que la veille globale
            int priority = Math.min(95, (int) Math.round(maxRisk * (own > 0 ? 0.85 : 0.6)) + (int) Math.min(list.size(), 5) * 2);
            List<String> actions = new ArrayList<>();
            actions.add(advice.forAlert(cat));
            list.stream().sorted(Comparator.comparingInt(ThreatAlert::getRiskScore).reversed()).limit(3)
                    .forEach(a -> actions.add("À traiter : " + a.getTitle() + " (" + a.getRiskScore() + "/100)"));
            String reason = list.size() + " alerte(s) ouverte(s)"
                    + (own > 0 ? ", dont " + own + " issue(s) de vos propres analyses" : " de veille globale")
                    + ". Risque maximal : " + maxRisk + "/100.";
            out.add(rec("threat-" + cat.name() + "-" + newest, "THREAT",
                    "Traiter " + list.size() + " alerte(s) « " + CATEGORY_FR.get(cat) + " »",
                    "Des menaces de type " + CATEGORY_FR.get(cat).toLowerCase(Locale.ROOT) + " attendent une action de votre part.",
                    reason, priority, actions, "/alerts", Map.of("category", cat.name()), "siren", "Alertes", false));
        });
        return open.keySet();
    }

    // ---- 4. Filtrage par contenu : CVE ↔ technologies ------------------------------------
    private void vulnerabilities(User user, List<Recommendation> out, Map<AttackCategory, Integer> exposure) {
        Map<String, String> matched = new LinkedHashMap<>(); // cveId → technologie
        Map<String, Vulnerability> byId = new HashMap<>();
        PageRequest page = PageRequest.of(0, 3, Sort.by(Sort.Order.desc("cvssScore"), Sort.Order.desc("publishedDate")));

        for (String tech : user.getTechnologies()) {
            for (Vulnerability v : vulns.search(tech, null, 7.0, null, null, page).getContent()) {
                matched.putIfAbsent(v.getCveId(), tech);
                byId.putIfAbsent(v.getCveId(), v);
            }
        }
        boolean targeted = !matched.isEmpty();
        if (!targeted) {
            // Pas de technologie déclarée (ou aucune correspondance) : les CVE critiques les plus récentes
            vulns.search(null, RiskLevel.CRITICAL, null, null, null,
                            PageRequest.of(0, 2, Sort.by(Sort.Order.desc("publishedDate"))))
                    .forEach(v -> { matched.put(v.getCveId(), null); byId.put(v.getCveId(), v); });
        } else {
            exposure.merge(AttackCategory.VULNERABILITY_EXPLOIT, matched.size(), Integer::sum);
        }

        matched.entrySet().stream()
                .map(e -> toCveRec(byId.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingInt(Recommendation::priority).reversed())
                .limit(MAX_CVE)
                .forEach(out::add);
    }

    private Recommendation toCveRec(Vulnerability v, String tech) {
        long age = v.getPublishedDate() == null ? 999 : ChronoUnit.DAYS.between(v.getPublishedDate(), LocalDate.now());
        int recency = age <= 30 ? 10 : age <= 365 ? 4 : 0;
        int priority = tech == null
                ? Math.min(60, (int) Math.round(v.getCvssScore() * 4) + recency)
                : Math.min(98, (int) Math.round(v.getCvssScore() * 8) + recency);
        String product = Optional.ofNullable(v.getProduct()).orElse(Optional.ofNullable(v.getVendor()).orElse("produit concerné"));
        List<String> actions = new ArrayList<>(v.getSolutions().stream().limit(3).toList());
        actions.addAll(advice.forVulnerability(v.getSeverity()));
        String reason = tech != null
                ? "Correspond à votre technologie « " + tech + " » — CVSS " + v.getCvssScore() + "/10"
                  + (age <= 30 ? ", publiée il y a " + age + " jour(s)." : ".")
                : "Vulnérabilité critique récente (CVSS " + v.getCvssScore() + "/10). Déclarez vos technologies pour un ciblage précis.";
        return rec("cve-" + v.getCveId(), "VULNERABILITY",
                "Corriger " + v.getCveId() + " (" + product + ")",
                truncate(Optional.ofNullable(v.getTitle()).orElse(v.getDescription()), 180),
                reason, priority, actions.stream().distinct().limit(5).toList(),
                "/vulnerabilities/" + v.getCveId(), Map.of(), "bug", "NVD", false);
    }

    // ---- 5. Défense : mesures MITRE ATT&CK -----------------------------------------------
    private void defense(List<Recommendation> out, Map<AttackCategory, Integer> exposure) {
        Map<String, Integer> weightByTechnique = new LinkedHashMap<>();
        Map<String, AttackCategory> sourceCategory = new HashMap<>();
        exposure.entrySet().stream().sorted(Map.Entry.<AttackCategory, Integer>comparingByValue().reversed())
                .forEach(e -> {
                    String t = TECHNIQUE_FOR.get(e.getKey());
                    weightByTechnique.merge(t, e.getValue(), Integer::sum);
                    sourceCategory.putIfAbsent(t, e.getKey());
                });
        weightByTechnique.entrySet().stream().limit(4).forEach(e ->
                techniques.findById(e.getKey()).ifPresent(t -> {
                    AttackCategory cat = sourceCategory.get(t.getId());
                    List<String> actions = t.getMitigations().isEmpty()
                            ? List.of(advice.forAlert(cat)) : t.getMitigations().stream().limit(4).toList();
                    out.add(rec("defense-" + t.getId(), "DEFENSE",
                            "Se protéger de la technique " + t.getId() + " — " + t.getName(),
                            "Mesures de protection recommandées par MITRE ATT&CK pour cette méthode d'attaque.",
                            "Technique associée aux menaces « " + CATEGORY_FR.get(cat) + " » que vous avez rencontrées (poids "
                                    + e.getValue() + ").",
                            Math.min(72, 38 + e.getValue() * 4), actions,
                            "/mitre", Map.of("technique", t.getId()), "shield-check", "MITRE ATT&CK", false));
                }));
    }

    // ---- 6. Tendances (filtrage collaboratif) ---------------------------------------------
    private void trends(User user, List<Recommendation> out, Map<AttackCategory, Integer> exposure,
                        Set<AttackCategory> alreadyInAlerts) {
        LocalDateTime since = LocalDateTime.now().minusDays(14);
        List<ThreatAlert> recent = alerts.findAllByOrderByCreatedAtDesc().stream()
                .filter(a -> a.getCreatedAt().isAfter(since) && a.getCategory() != null).toList();

        Map<AttackCategory, List<ThreatAlert>> byCat = recent.stream()
                .collect(Collectors.groupingBy(ThreatAlert::getCategory, () -> new EnumMap<>(AttackCategory.class), Collectors.toList()));

        byCat.entrySet().stream()
                // menaces que l'utilisateur n'a pas encore rencontrées et qui ne figurent pas déjà dans ses alertes
                .filter(e -> !exposure.containsKey(e.getKey()) && !alreadyInAlerts.contains(e.getKey()))
                .map(e -> {
                    long otherUsers = e.getValue().stream()
                            .filter(a -> !a.isGlobal() && !Objects.equals(a.getUser().getId(), user.getId()))
                            .map(a -> a.getUser().getId()).distinct().count();
                    return Map.entry(e, otherUsers);
                })
                .filter(x -> x.getKey().getValue().size() >= 2 || x.getValue() >= 1)
                .sorted(Comparator.comparingInt((Map.Entry<Map.Entry<AttackCategory, List<ThreatAlert>>, Long> x) ->
                        x.getKey().getValue().size()).reversed())
                .limit(3)
                .forEach(x -> {
                    AttackCategory cat = x.getKey().getKey();
                    int count = x.getKey().getValue().size();
                    long others = x.getValue();
                    String reason = count + " signalement(s) sur la plateforme ces 14 derniers jours"
                            + (others > 0 ? ", " + others + " autre(s) utilisateur(s) touché(s)" : "")
                            + ". Vous n'avez pas encore été exposé à cette menace.";
                    out.add(rec("trend-" + cat.name(), "TREND",
                            "Anticiper la menace en hausse : " + CATEGORY_FR.get(cat),
                            "Cette menace circule actuellement : mieux vaut se préparer avant d'être ciblé.",
                            reason, Math.min(60, 28 + count * 2 + (int) others * 6),
                            List.of(advice.forAlert(cat), "Consultez la technique MITRE associée pour comprendre le mode opératoire."),
                            "/mitre", Map.of("technique", TECHNIQUE_FOR.get(cat)), "activity", "Tendance plateforme", false));
                });
    }

    // =====================================================================================
    // Utilitaires
    // =====================================================================================

    /**
     * Indice de protection (0–100) : décroissance exponentielle de la somme des priorités au carré.
     * Les recommandations urgentes pèsent beaucoup plus que les conseils mineurs, et l'indice ne tombe jamais
     * brutalement à zéro : une seule action à 85 donne ≈ 91, une vingtaine d'actions importantes ≈ 30.
     */
    private int protectionIndex(List<Recommendation> active) {
        double load = active.stream().mapToDouble(r -> r.priority() * (double) r.priority()).sum();
        return (int) Math.round(100 * Math.exp(-load / 80_000));
    }

    private static Recommendation rec(String key, String category, String title, String description, String reason,
                                      int priority, List<String> actions, String link, Map<String, String> params,
                                      String icon, String source, boolean autoResolve) {
        int p = Math.max(0, Math.min(100, priority));
        return new Recommendation(key, category, title, description, reason, p, RiskLevel.fromScore(p), actions,
                link, params, icon, source, autoResolve, "ACTIVE", null);
    }

    private static String iconFor(String category) {
        return switch (category == null ? "" : category) {
            case "ACCOUNT" -> "user";
            case "BEHAVIOR" -> "eye";
            case "THREAT" -> "siren";
            case "VULNERABILITY" -> "bug";
            case "DEFENSE" -> "shield-check";
            case "TREND" -> "activity";
            default -> "circle";
        };
    }

    private static boolean indicatorMatch(List<EmailAnalysis> list, String... words) {
        return list.stream().flatMap(e -> e.getIndicators().stream())
                .map(i -> i.toLowerCase(Locale.ROOT))
                .anyMatch(i -> Arrays.stream(words).anyMatch(i::contains));
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) return "(sans objet)";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
