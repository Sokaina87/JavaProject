-- =====================================================================
-- CyberGuard AI — Vues SQL pour les tableaux de bord Power BI
-- À exécuter sur la base PostgreSQL APRÈS le premier démarrage du backend
-- (les tables sont créées automatiquement par Hibernate).
--   psql -h localhost -U root -d cyberguard -f database/powerbi_views.sql
-- ou : docker exec -i cyberguard-db psql -U root -d cyberguard < database/powerbi_views.sql
-- Power BI : Obtenir les données > Base de données PostgreSQL > localhost / cyberguard
-- =====================================================================

-- Analyses (emails + URLs) unifiées, une ligne par analyse
CREATE OR REPLACE VIEW v_pbi_analyses AS
SELECT 'EMAIL'::text AS type_analyse, e.id, u.email AS utilisateur, u.company AS entreprise,
       e.risk_score AS score_risque, e.risk_level AS niveau_risque, e.verdict,
       e.created_at AS date_analyse, DATE(e.created_at) AS jour
FROM email_analyses e LEFT JOIN users u ON u.id = e.user_id
UNION ALL
SELECT 'URL', c.id, u.email, u.company, c.risk_score, c.risk_level, c.verdict, c.created_at, DATE(c.created_at)
FROM url_checks c LEFT JOIN users u ON u.id = c.user_id;

-- Tendance quotidienne des analyses et des menaces détectées
CREATE OR REPLACE VIEW v_pbi_tendance_quotidienne AS
SELECT jour, type_analyse,
       COUNT(*) AS nb_analyses,
       COUNT(*) FILTER (WHERE niveau_risque IN ('HIGH', 'CRITICAL')) AS nb_menaces,
       ROUND(AVG(score_risque), 1) AS score_moyen
FROM v_pbi_analyses
GROUP BY jour, type_analyse;

-- Alertes de menaces (classification, gravité, statut)
CREATE OR REPLACE VIEW v_pbi_alertes AS
SELECT a.id, a.title AS titre, a.category AS categorie, a.severity AS gravite, a.risk_score AS score_risque,
       a.status AS statut, a.source, a.mitre_technique_id AS technique_mitre, a.related_cve_id AS cve,
       CASE WHEN a.user_id IS NULL THEN 'Globale' ELSE 'Utilisateur' END AS portee,
       a.created_at AS date_creation, DATE(a.created_at) AS jour
FROM threat_alerts a;

-- Vulnérabilités (CVE) : gravité, score CVSS, éditeur, année
CREATE OR REPLACE VIEW v_pbi_vulnerabilites AS
SELECT v.cve_id, v.title AS titre, v.severity AS gravite, v.cvss_score AS score_cvss,
       v.attack_vector AS vecteur_attaque, v.vendor AS editeur, v.product AS produit, v.cwe_id AS cwe,
       v.published_date AS date_publication, EXTRACT(YEAR FROM v.published_date)::int AS annee
FROM vulnerabilities v;

-- Techniques MITRE ATT&CK par tactique
CREATE OR REPLACE VIEW v_pbi_mitre AS
SELECT t.id AS tactique_id, t.name_fr AS tactique, t.order_index AS ordre,
       tt.mitre_technique_id AS technique_id, te.name AS technique
FROM mitre_tactics t
JOIN mitre_technique_tactics tt ON tt.tactic_id = t.id
JOIN mitre_techniques te ON te.id = tt.mitre_technique_id;

-- Utilisateurs (sans données sensibles)
CREATE OR REPLACE VIEW v_pbi_utilisateurs AS
SELECT u.id, u.role, u.company AS entreprise, u.enabled AS actif, u.two_factor_enabled AS double_auth,
       u.created_at AS date_inscription, u.last_login AS derniere_connexion
FROM users u;
