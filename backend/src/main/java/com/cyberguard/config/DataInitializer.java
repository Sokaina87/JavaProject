package com.cyberguard.config;

import com.cyberguard.dto.AnalysisDtos.EmailAnalysisRequest;
import com.cyberguard.model.*;
import com.cyberguard.repository.*;
import com.cyberguard.service.EmailAnalyzerService;
import com.cyberguard.service.RecommendationService;
import com.cyberguard.service.UrlCheckerService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Initialise la base au premier démarrage : comptes de démonstration, sources de données,
 * CVE de référence, matrice MITRE ATT&CK, liste noire et alertes d'exemple.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository users;
    private final VulnerabilityRepository vulns;
    private final MitreTacticRepository tactics;
    private final MitreTechniqueRepository techniques;
    private final DataSourceRepository sources;
    private final BlacklistedDomainRepository blacklist;
    private final ThreatAlertRepository alerts;
    private final PasswordEncoder encoder;
    private final ObjectMapper mapper;
    private final EmailAnalyzerService emailAnalyzer;
    private final UrlCheckerService urlChecker;
    private final RecommendationService recommendations;

    @Value("${app.seed.demo-data:true}")
    private boolean demoData;

    public DataInitializer(UserRepository users, VulnerabilityRepository vulns, MitreTacticRepository tactics,
                           MitreTechniqueRepository techniques, DataSourceRepository sources,
                           BlacklistedDomainRepository blacklist, ThreatAlertRepository alerts,
                           PasswordEncoder encoder, ObjectMapper mapper, EmailAnalyzerService emailAnalyzer,
                           UrlCheckerService urlChecker, RecommendationService recommendations) {
        this.users = users;
        this.vulns = vulns;
        this.tactics = tactics;
        this.techniques = techniques;
        this.sources = sources;
        this.blacklist = blacklist;
        this.alerts = alerts;
        this.encoder = encoder;
        this.mapper = mapper;
        this.emailAnalyzer = emailAnalyzer;
        this.urlChecker = urlChecker;
        this.recommendations = recommendations;
    }

    @Override
    public void run(String... args) throws Exception {
        seedVulnerabilities();
        seedMitre();
        seedDataSources();
        seedBlacklist();
        if (users.count() == 0) {
            User admin = createUser("Administrateur CyberGuard", "admin@cyberguard.ai", "Admin@1234", Role.ADMIN, "CyberGuard AI");
            User client = createUser("Client Démo", "client@cyberguard.ai", "Client@1234", Role.CLIENT, "Entreprise Démo");
            log.info("Comptes de démonstration créés : {} / Admin@1234 et {} / Client@1234", admin.getEmail(), client.getEmail());
            if (demoData) {
                client.getTechnologies().addAll(List.of("apache", "windows", "fortinet"));
                users.save(client);
                seedDemoActivity(client);
            }
        }
    }

    private User createUser(String name, String email, String password, Role role, String company) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPassword(encoder.encode(password));
        u.setRole(role);
        u.setCompany(company);
        u.setPasswordChangedAt(LocalDateTime.now());
        return users.save(u);
    }

    private void seedVulnerabilities() throws Exception {
        if (vulns.count() > 0) return;
        try (InputStream in = new ClassPathResource("seed/vulnerabilities.json").getInputStream()) {
            List<Vulnerability> list = mapper.readValue(in, new TypeReference<>() {});
            vulns.saveAll(list);
            log.info("{} vulnérabilités de référence importées", list.size());
        }
    }

    private void seedMitre() throws Exception {
        if (tactics.count() > 0) return;
        try (InputStream in = new ClassPathResource("seed/mitre.json").getInputStream()) {
            JsonNode root = mapper.readTree(in);
            List<MitreTactic> t = mapper.convertValue(root.get("tactics"), new TypeReference<>() {});
            List<MitreTechnique> tech = mapper.convertValue(root.get("techniques"), new TypeReference<>() {});
            tactics.saveAll(t);
            techniques.saveAll(tech);
            log.info("MITRE ATT&CK : {} tactiques et {} techniques importées", t.size(), tech.size());
        }
    }

    private void seedDataSources() {
        if (sources.count() > 0) return;
        sources.save(source("NVD - National Vulnerability Database", "NVD",
                "https://services.nvd.nist.gov/rest/json/cves/2.0",
                "Base de vulnérabilités du NIST (API CVE 2.0). Une clé API gratuite augmente la limite de requêtes.", 24));
        sources.save(source("PhishTank", "PHISHTANK",
                "http://data.phishtank.com/data/{apiKey}/online-valid.json",
                "Base collaborative d'URLs de phishing vérifiées. Renseignez votre clé d'application PhishTank.", 6));
        sources.save(source("MITRE ATT&CK Enterprise", "MITRE",
                "https://raw.githubusercontent.com/mitre/cti/master/enterprise-attack/enterprise-attack.json",
                "Matrice des tactiques et techniques d'attaque (format STIX 2.1).", 168));
        sources.save(source("OpenPhish (flux communautaire)", "CUSTOM",
                "https://openphish.com/feed.txt",
                "Flux texte d'URLs de phishing actives (une URL par ligne).", 12));
    }

    private static DataSource source(String name, String type, String url, String desc, int interval) {
        DataSource ds = new DataSource();
        ds.setName(name);
        ds.setType(type);
        ds.setUrl(url);
        ds.setDescription(desc);
        ds.setSyncIntervalHours(interval);
        ds.setEnabled(!"PHISHTANK".equals(type));   // PhishTank nécessite une clé : désactivé par défaut
        if (!ds.isEnabled()) ds.setStatus("DISABLED");
        return ds;
    }

    /** Domaines fictifs de démonstration (remplacés/complétés par les synchronisations PhishTank / OpenPhish). */
    private void seedBlacklist() {
        if (blacklist.count() > 0) return;
        List.of("paypal-verification-compte.xyz", "secure-login-microsoft365.top", "amazon-remboursement-client.click",
                "impots-gouv-remboursement.info", "netflix-paiement-update.tk", "dhl-suivi-colis-livraison.ml",
                "banque-securite-alerte.ga", "free-bitcoin-giveaway.cf")
            .forEach(d -> blacklist.save(new BlacklistedDomain(d, "Démo CyberGuard", "Phishing")));
    }

    private void seedDemoActivity(User client) {
        emailAnalyzer.analyze(client, new EmailAnalysisRequest("service-client@paypa1-secure.xyz",
                "URGENT : votre compte PayPal sera suspendu",
                "Cher client,\n\nNous avons détecté une activité inhabituelle. Votre compte sera suspendu dans les 24 heures "
                + "si vous ne confirmez pas vos informations.\nCliquez ici : http://192.168.10.5/paypal/login\n"
                + "Merci de saisir votre mot de passe et votre numéro de carte pour vérifier votre compte.\n\nService PayPal"));
        emailAnalyzer.analyze(client, new EmailAnalysisRequest("marie.dupont@entreprise-demo.fr",
                "Compte rendu de la réunion de lundi",
                "Bonjour,\n\nVous trouverez ci-dessous le compte rendu de la réunion projet. "
                + "Les prochaines étapes sont prévues pour la semaine prochaine.\n\nBonne journée,\nMarie"));
        urlChecker.check(client, "http://secure-login-microsoft365.top/verify/account");
        urlChecker.check(client, "https://github.com/spring-projects/spring-boot");

        alerts.save(alert("Campagne de phishing ciblant les clients bancaires",
                "Vague d'emails usurpant l'identité de banques françaises et demandant une « vérification de sécurité ».",
                AttackCategory.PHISHING, RiskLevel.HIGH, 75, "SYSTEM", "T1566", null));
        alerts.save(alert("Ransomware : exploitation de services RDP exposés",
                "Des opérateurs de ransomware exploitent des accès RDP exposés sur Internet avec des mots de passe faibles.",
                AttackCategory.RANSOMWARE, RiskLevel.CRITICAL, 90, "SYSTEM", "T1486", null));
        alerts.save(alert("Vulnérabilité critique Log4Shell toujours exploitée",
                "Des scans massifs recherchent encore des serveurs vulnérables à Log4Shell.",
                AttackCategory.VULNERABILITY_EXPLOIT, RiskLevel.CRITICAL, 100, "NVD", "T1190", "CVE-2021-44228"));
        alerts.save(alert("Attaques par force brute sur les comptes Microsoft 365",
                "Recrudescence de tentatives de password spraying sur les comptes de messagerie professionnels.",
                AttackCategory.BRUTE_FORCE, RiskLevel.MEDIUM, 50, "SYSTEM", "T1110", null));
    }

    private ThreatAlert alert(String title, String desc, AttackCategory cat, RiskLevel sev, int score,
                              String source, String technique, String cve) {
        ThreatAlert a = new ThreatAlert();
        a.setTitle(title);
        a.setDescription(desc);
        a.setCategory(cat);
        a.setSeverity(sev);
        a.setRiskScore(score);
        a.setSource(source);
        a.setMitreTechniqueId(technique);
        a.setRelatedCveId(cve);
        a.setRecommendation(recommendations.forAlert(cat));
        return a;
    }
}
