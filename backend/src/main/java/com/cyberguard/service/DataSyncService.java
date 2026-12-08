package com.cyberguard.service;

import com.cyberguard.exception.ApiException;
import com.cyberguard.model.*;
import com.cyberguard.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Synchronisation des sources de données externes :
 *  - NVD  (API CVE 2.0)              → table vulnerabilities
 *  - PHISHTANK / CUSTOM (flux d'URL) → table blacklisted_domains
 *  - MITRE (STIX enterprise-attack)  → tables mitre_techniques
 */
@Service
public class DataSyncService {

    private static final Logger log = LoggerFactory.getLogger(DataSyncService.class);
    private static final DateTimeFormatter NVD_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
    private static final int MAX_BLACKLIST_IMPORT = 5000;
    private static final Map<String, String> TACTIC_IDS = Map.ofEntries(
            Map.entry("reconnaissance", "TA0043"), Map.entry("resource-development", "TA0042"),
            Map.entry("initial-access", "TA0001"), Map.entry("execution", "TA0002"),
            Map.entry("persistence", "TA0003"), Map.entry("privilege-escalation", "TA0004"),
            Map.entry("defense-evasion", "TA0005"), Map.entry("credential-access", "TA0006"),
            Map.entry("discovery", "TA0007"), Map.entry("lateral-movement", "TA0008"),
            Map.entry("collection", "TA0009"), Map.entry("command-and-control", "TA0011"),
            Map.entry("exfiltration", "TA0010"), Map.entry("impact", "TA0040"));

    private final DataSourceRepository sources;
    private final VulnerabilityRepository vulns;
    private final BlacklistedDomainRepository blacklist;
    private final MitreTechniqueRepository techniques;
    private final ThreatAlertRepository alerts;
    private final RecommendationService recommendations;
    private final ObjectMapper mapper;
    private final RestClient http;

    public DataSyncService(DataSourceRepository sources, VulnerabilityRepository vulns,
                           BlacklistedDomainRepository blacklist, MitreTechniqueRepository techniques,
                           ThreatAlertRepository alerts, RecommendationService recommendations, ObjectMapper mapper) {
        this.sources = sources;
        this.vulns = vulns;
        this.blacklist = blacklist;
        this.techniques = techniques;
        this.alerts = alerts;
        this.recommendations = recommendations;
        this.mapper = mapper;
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(120));
        this.http = RestClient.builder().requestFactory(factory)
                .defaultHeader("User-Agent", "CyberGuardAI/1.0").build();
    }

    /** Synchronisation automatique : toutes les heures, on synchronise les sources dont l'intervalle est écoulé. */
    @Scheduled(fixedDelayString = "${app.sync.check-interval-ms:3600000}", initialDelay = 120_000)
    public void scheduledSync() {
        for (DataSource ds : sources.findAll()) {
            if (!ds.isEnabled()) continue;
            boolean due = ds.getLastSync() == null
                    || ds.getLastSync().plusHours(ds.getSyncIntervalHours()).isBefore(LocalDateTime.now());
            if (due) {
                try { sync(ds.getId()); } catch (Exception e) { log.warn("Sync {} échouée : {}", ds.getName(), e.getMessage()); }
            }
        }
    }

    public DataSource sync(Long id) {
        DataSource ds = sources.findById(id).orElseThrow(() -> ApiException.notFound("Source introuvable"));
        if (!ds.isEnabled()) throw ApiException.badRequest("La source est désactivée");
        ds.setStatus("SYNCING");
        sources.save(ds);
        try {
            String msg = switch (ds.getType()) {
                case "NVD" -> syncNvd(ds);
                case "PHISHTANK", "CUSTOM" -> syncUrlFeed(ds);
                case "MITRE" -> syncMitre(ds);
                default -> throw new IllegalStateException("Type de source inconnu : " + ds.getType());
            };
            ds.setStatus("ACTIVE");
            ds.setLastMessage(msg);
        } catch (Exception e) {
            log.warn("Erreur de synchronisation {} : {}", ds.getName(), e.getMessage());
            ds.setStatus("ERROR");
            ds.setLastMessage("Erreur : " + e.getMessage());
        }
        ds.setLastSync(LocalDateTime.now());
        return sources.save(ds);
    }

    // ------------------------------------------------------------------ NVD
    private String syncNvd(DataSource ds) throws Exception {
        LocalDateTime end = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime start = end.minusDays(7);
        String base = (ds.getUrl() == null || ds.getUrl().isBlank())
                ? "https://services.nvd.nist.gov/rest/json/cves/2.0" : ds.getUrl();
        URI uri = URI.create(base + "?resultsPerPage=200&pubStartDate=" + start.format(NVD_DATE)
                + "&pubEndDate=" + end.format(NVD_DATE));

        var req = http.get().uri(uri);
        if (ds.isHasApiKey()) req = req.header("apiKey", ds.getApiKey());
        String body = req.retrieve().body(String.class);
        JsonNode root = mapper.readTree(body);

        int created = 0, updated = 0;
        for (JsonNode item : root.path("vulnerabilities")) {
            JsonNode cve = item.path("cve");
            String id = cve.path("id").asText();
            if (id.isBlank()) continue;
            Vulnerability v = vulns.findByCveIdIgnoreCase(id).orElse(null);
            boolean isNew = v == null;
            if (isNew) v = new Vulnerability();
            mapNvd(cve, v);
            vulns.save(v);
            if (isNew) {
                created++;
                if (v.getSeverity() == RiskLevel.CRITICAL) createCveAlert(v);
            } else updated++;
        }
        ds.setRecordsCount(vulns.count());
        return "NVD : " + created + " nouvelles CVE, " + updated + " mises à jour (7 derniers jours)";
    }

    private void mapNvd(JsonNode cve, Vulnerability v) {
        v.setCveId(cve.path("id").asText());
        v.setSource("NVD");
        for (JsonNode d : cve.path("descriptions")) {
            if ("en".equals(d.path("lang").asText())) v.setDescription(d.path("value").asText());
        }
        String desc = Optional.ofNullable(v.getDescription()).orElse("");
        v.setTitle(desc.length() > 120 ? desc.substring(0, 117) + "..." : desc);
        v.setPublishedDate(parseDate(cve.path("published").asText()));
        v.setLastModifiedDate(parseDate(cve.path("lastModified").asText()));

        JsonNode metrics = cve.path("metrics");
        JsonNode cvss = null;
        for (String key : List.of("cvssMetricV40", "cvssMetricV31", "cvssMetricV30")) {
            if (metrics.path(key).isArray() && !metrics.path(key).isEmpty()) {
                cvss = metrics.path(key).get(0).path("cvssData");
                break;
            }
        }
        if (cvss != null) {
            v.setCvssScore(cvss.path("baseScore").asDouble());
            v.setCvssVector(cvss.path("vectorString").asText(null));
            v.setCvssVersion(cvss.path("version").asText(null));
            v.setAttackVector(cvss.path("attackVector").asText(null));
            v.setAttackComplexity(cvss.path("attackComplexity").asText(null));
            v.setPrivilegesRequired(cvss.path("privilegesRequired").asText(null));
            v.setUserInteraction(cvss.path("userInteraction").asText(null));
            v.setConfidentialityImpact(cvss.path("confidentialityImpact").asText(cvss.path("vulnConfidentialityImpact").asText(null)));
            v.setIntegrityImpact(cvss.path("integrityImpact").asText(cvss.path("vulnIntegrityImpact").asText(null)));
            v.setAvailabilityImpact(cvss.path("availabilityImpact").asText(cvss.path("vulnAvailabilityImpact").asText(null)));
        }
        v.setSeverity(RiskLevel.fromCvss(v.getCvssScore()));

        for (JsonNode w : cve.path("weaknesses")) {
            for (JsonNode d : w.path("description")) {
                String val = d.path("value").asText();
                if (val.startsWith("CWE-")) { v.setCweId(val); break; }
            }
        }

        // Systèmes concernés à partir des CPE (cpe:2.3:a:vendor:product:version:...)
        Set<String> systems = new LinkedHashSet<>();
        for (JsonNode conf : cve.path("configurations")) {
            for (JsonNode node : conf.path("nodes")) {
                for (JsonNode match : node.path("cpeMatch")) {
                    if (!match.path("vulnerable").asBoolean()) continue;
                    String[] p = match.path("criteria").asText().split(":");
                    if (p.length < 6) continue;
                    if (v.getVendor() == null) { v.setVendor(p[3]); v.setProduct(p[4]); }
                    String version = "*".equals(p[5]) ? describeRange(match) : p[5];
                    systems.add(p[3] + " " + p[4] + (version.isEmpty() ? "" : " " + version));
                    if (systems.size() >= 30) break;
                }
            }
        }
        v.setAffectedSystems(new ArrayList<>(systems));

        List<String> refs = new ArrayList<>();
        List<String> solutions = new ArrayList<>();
        for (JsonNode r : cve.path("references")) {
            String url = r.path("url").asText();
            if (refs.size() < 15) refs.add(url);
            for (JsonNode tag : r.path("tags")) {
                if (("Patch".equals(tag.asText()) || "Vendor Advisory".equals(tag.asText())) && solutions.size() < 5) {
                    solutions.add(("Patch".equals(tag.asText()) ? "Correctif : " : "Avis de l'éditeur : ") + url);
                    break;
                }
            }
        }
        if (solutions.isEmpty()) solutions.add("Consultez les références et l'avis de l'éditeur pour connaître le correctif disponible.");
        v.setReferenceUrls(refs);
        v.setSolutions(solutions);
    }

    private static String describeRange(JsonNode m) {
        List<String> parts = new ArrayList<>();
        if (m.has("versionStartIncluding")) parts.add(">= " + m.path("versionStartIncluding").asText());
        if (m.has("versionStartExcluding")) parts.add("> " + m.path("versionStartExcluding").asText());
        if (m.has("versionEndIncluding")) parts.add("<= " + m.path("versionEndIncluding").asText());
        if (m.has("versionEndExcluding")) parts.add("< " + m.path("versionEndExcluding").asText());
        return String.join(" et ", parts);
    }

    private void createCveAlert(Vulnerability v) {
        ThreatAlert a = new ThreatAlert();
        a.setTitle("Nouvelle vulnérabilité critique : " + v.getCveId());
        a.setDescription(v.getTitle());
        a.setCategory(AttackCategory.VULNERABILITY_EXPLOIT);
        a.setSeverity(RiskLevel.CRITICAL);
        a.setRiskScore((int) Math.round(v.getCvssScore() * 10));
        a.setSource("NVD");
        a.setRelatedCveId(v.getCveId());
        a.setMitreTechniqueId("T1190");
        a.setRecommendation(recommendations.forAlert(AttackCategory.VULNERABILITY_EXPLOIT));
        alerts.save(a);
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.length() < 10) return null;
        return LocalDate.parse(s.substring(0, 10));
    }

    // -------------------------------------------------------- PhishTank / flux d'URL
    private String syncUrlFeed(DataSource ds) throws Exception {
        if (ds.getUrl() == null || ds.getUrl().isBlank()) throw new IllegalStateException("URL du flux non configurée");
        String url = ds.getUrl();
        if (ds.isHasApiKey()) url = url.replace("{apiKey}", ds.getApiKey());
        String body = http.get().uri(URI.create(url)).retrieve().body(String.class);
        if (body == null) throw new IllegalStateException("Réponse vide");

        List<String> urls = new ArrayList<>();
        String trimmed = body.trim();
        if (trimmed.startsWith("[")) {
            for (JsonNode n : mapper.readTree(trimmed)) {           // format PhishTank JSON
                String u = n.path("url").asText(null);
                if (u != null) urls.add(u);
            }
        } else {
            for (String line : trimmed.split("\\R")) {               // une URL ou un domaine par ligne
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) urls.add(line);
            }
        }

        int added = 0;
        for (String u : urls) {
            if (added >= MAX_BLACKLIST_IMPORT) break;
            String host = hostOf(u);
            if (host == null || blacklist.existsByDomainIgnoreCase(host)) continue;
            blacklist.save(new BlacklistedDomain(host, ds.getName(), "Phishing"));
            added++;
        }
        ds.setRecordsCount(blacklist.count());
        return ds.getName() + " : " + added + " nouveaux domaines malveillants importés (" + urls.size() + " entrées lues)";
    }

    private static String hostOf(String u) {
        try {
            String s = u.matches("(?i)^[a-z]+://.*") ? u : "http://" + u;
            String h = URI.create(s.split("\\s")[0]).getHost();
            return h == null ? null : h.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- MITRE ATT&CK
    private String syncMitre(DataSource ds) throws Exception {
        String url = (ds.getUrl() == null || ds.getUrl().isBlank())
                ? "https://raw.githubusercontent.com/mitre/cti/master/enterprise-attack/enterprise-attack.json" : ds.getUrl();
        byte[] body = http.get().uri(URI.create(url)).retrieve().body(byte[].class);
        JsonNode root = mapper.readTree(body);

        Map<String, String> coaNames = new HashMap<>();             // course-of-action id → "M1017 - User Training"
        Map<String, String> patternExternalIds = new HashMap<>();   // attack-pattern id → T1566
        Map<String, List<String>> mitigations = new HashMap<>();
        List<JsonNode> patterns = new ArrayList<>();

        for (JsonNode o : root.path("objects")) {
            if (o.path("revoked").asBoolean() || o.path("x_mitre_deprecated").asBoolean()) continue;
            String type = o.path("type").asText();
            if ("course-of-action".equals(type)) {
                coaNames.put(o.path("id").asText(), externalId(o) + " - " + o.path("name").asText());
            } else if ("attack-pattern".equals(type) && !o.path("x_mitre_is_subtechnique").asBoolean()) {
                patternExternalIds.put(o.path("id").asText(), externalId(o));
                patterns.add(o);
            }
        }
        for (JsonNode o : root.path("objects")) {
            if ("relationship".equals(o.path("type").asText()) && "mitigates".equals(o.path("relationship_type").asText())) {
                String coa = coaNames.get(o.path("source_ref").asText());
                String tech = patternExternalIds.get(o.path("target_ref").asText());
                if (coa != null && tech != null) mitigations.computeIfAbsent(tech, k -> new ArrayList<>()).add(coa);
            }
        }

        int created = 0, updated = 0;
        for (JsonNode p : patterns) {
            String id = externalId(p);
            if (id == null || !id.startsWith("T")) continue;
            MitreTechnique t = techniques.findById(id).orElse(null);
            boolean isNew = t == null;
            if (isNew) { t = new MitreTechnique(); t.setId(id); }
            t.setName(p.path("name").asText());
            if (isNew) t.setDescription(p.path("description").asText());   // conserve les descriptions FR existantes
            List<String> tacticIds = new ArrayList<>();
            for (JsonNode k : p.path("kill_chain_phases")) {
                String tid = TACTIC_IDS.get(k.path("phase_name").asText());
                if (tid != null) tacticIds.add(tid);
            }
            t.setTacticIds(tacticIds);
            List<String> platforms = new ArrayList<>();
            p.path("x_mitre_platforms").forEach(n -> platforms.add(n.asText()));
            t.setPlatforms(platforms);
            if (isNew || t.getMitigations().isEmpty()) {
                t.setMitigations(new ArrayList<>(mitigations.getOrDefault(id, List.of())));
            }
            if (p.has("x_mitre_detection") && (t.getDetection() == null || t.getDetection().isBlank())) {
                t.setDetection(p.path("x_mitre_detection").asText());
            }
            techniques.save(t);
            if (isNew) created++; else updated++;
        }
        ds.setRecordsCount(techniques.count());
        return "MITRE ATT&CK : " + created + " nouvelles techniques, " + updated + " mises à jour";
    }

    private static String externalId(JsonNode o) {
        for (JsonNode r : o.path("external_references")) {
            if ("mitre-attack".equals(r.path("source_name").asText())) return r.path("external_id").asText();
        }
        return null;
    }
}
