package com.cyberguard.service;

import com.cyberguard.model.AttackCategory;
import com.cyberguard.model.RiskLevel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Système de recommandation : propose des mesures de protection adaptées
 * au type de menace et au niveau de risque détecté.
 */
@Service
public class RecommendationService {

    public List<String> forEmail(RiskLevel level, List<String> indicators) {
        List<String> r = new ArrayList<>();
        switch (level) {
            case CRITICAL, HIGH -> {
                r.add("Ne cliquez sur aucun lien et n'ouvrez aucune pièce jointe de cet email.");
                r.add("Ne répondez pas et ne communiquez aucune information personnelle ou bancaire.");
                r.add("Signalez l'email comme hameçonnage (phishing) à votre service informatique ou via signal-spam.fr.");
                r.add("Supprimez l'email après l'avoir signalé.");
            }
            case MEDIUM -> {
                r.add("Vérifiez l'identité de l'expéditeur par un autre canal (téléphone, site officiel).");
                r.add("Survolez les liens pour vérifier leur destination réelle avant de cliquer.");
                r.add("N'ouvrez les pièces jointes qu'après une analyse antivirus.");
            }
            case LOW -> r.add("Aucune menace majeure détectée. Restez vigilant face aux demandes inhabituelles.");
        }
        if (indicators.stream().anyMatch(i -> i.toLowerCase().contains("mot de passe") || i.toLowerCase().contains("identifiants"))) {
            r.add("Si vous avez déjà saisi vos identifiants, changez immédiatement votre mot de passe et activez la 2FA.");
        }
        if (indicators.stream().anyMatch(i -> i.toLowerCase().contains("pièce jointe"))) {
            r.add("Les pièces jointes exécutables (.exe, .js, .vbs, macros Office) sont un vecteur majeur de malware.");
        }
        if (indicators.stream().anyMatch(i -> i.toLowerCase().contains("paiement") || i.toLowerCase().contains("virement"))) {
            r.add("Pour toute demande de virement, appliquez une double validation (fraude au président).");
        }
        return r;
    }

    public List<String> forUrl(RiskLevel level, boolean https, boolean blacklisted) {
        List<String> r = new ArrayList<>();
        if (blacklisted) {
            r.add("Ce domaine figure sur une liste noire de sites malveillants : n'y accédez pas.");
        }
        switch (level) {
            case CRITICAL, HIGH -> {
                r.add("N'ouvrez pas ce lien et ne saisissez aucune donnée sur ce site.");
                r.add("Si vous l'avez déjà ouvert, lancez une analyse antivirus complète.");
                r.add("Si vous y avez saisi un mot de passe, changez-le immédiatement sur le site officiel.");
            }
            case MEDIUM -> {
                r.add("Accédez plutôt au site en tapant vous-même l'adresse officielle dans le navigateur.");
                r.add("Vérifiez soigneusement l'orthographe du nom de domaine.");
            }
            case LOW -> r.add("Le lien ne présente pas d'indicateur de risque majeur.");
        }
        if (!https) r.add("Le site n'utilise pas HTTPS : ne transmettez jamais de données sensibles.");
        return r;
    }

    public String forAlert(AttackCategory category) {
        return switch (category) {
            case PHISHING -> "Sensibilisez les utilisateurs, activez le filtrage anti-phishing et la 2FA.";
            case MALWARE -> "Isolez la machine, lancez une analyse antivirus et appliquez les mises à jour.";
            case RANSOMWARE -> "Isolez le réseau concerné, vérifiez vos sauvegardes hors-ligne, ne payez pas la rançon.";
            case DDOS -> "Activez la protection anti-DDoS de votre hébergeur et limitez le débit (rate limiting).";
            case BRUTE_FORCE -> "Imposez des mots de passe robustes, la 2FA et le verrouillage après échecs.";
            case DATA_LEAK -> "Identifiez les données exposées, réinitialisez les accès et notifiez la CNIL si nécessaire.";
            case VULNERABILITY_EXPLOIT -> "Appliquez le correctif du fournisseur en priorité ou une mesure de contournement.";
            case SUSPICIOUS_URL -> "Bloquez le domaine au niveau du proxy/DNS et prévenez les utilisateurs.";
            case SOCIAL_ENGINEERING -> "Vérifiez toute demande inhabituelle par un second canal de communication.";
        };
    }

    public List<String> forVulnerability(RiskLevel severity) {
        List<String> r = new ArrayList<>();
        switch (severity) {
            case CRITICAL -> r.add("Correctif à appliquer en urgence (sous 24 à 72 h).");
            case HIGH -> r.add("Correctif à appliquer rapidement (sous 7 jours).");
            case MEDIUM -> r.add("Correctif à planifier lors du prochain cycle de maintenance (sous 30 jours).");
            case LOW -> r.add("Correctif à appliquer selon la politique de maintenance habituelle.");
        }
        r.add("Inventoriez les systèmes concernés et vérifiez leur version.");
        r.add("Surveillez les journaux à la recherche de tentatives d'exploitation.");
        return r;
    }
}
