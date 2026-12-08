/** Libellés français et couleurs associés aux valeurs renvoyées par l'API. */

export const RISK_LABELS: Record<string, string> = {
  LOW: 'Faible', MEDIUM: 'Moyen', HIGH: 'Élevé', CRITICAL: 'Critique'
};

/** Palette de statuts : une couleur n'est jamais utilisée sans son libellé. */
export const RISK_COLORS: Record<string, string> = {
  LOW: 'var(--status-good)', MEDIUM: 'var(--status-warning)',
  HIGH: 'var(--status-serious)', CRITICAL: 'var(--status-critical)'
};

export const RISK_ICONS: Record<string, string> = {
  LOW: 'shield-check', MEDIUM: 'alert-circle', HIGH: 'alert-triangle', CRITICAL: 'x-octagon'
};

export const VERDICT_LABELS: Record<string, string> = {
  SAFE: 'Sûr', SUSPICIOUS: 'Suspect', PHISHING: 'Phishing', MALICIOUS: 'Malveillant'
};

export const VERDICT_LEVEL: Record<string, string> = {
  SAFE: 'LOW', SUSPICIOUS: 'MEDIUM', PHISHING: 'CRITICAL', MALICIOUS: 'CRITICAL'
};

export const CATEGORY_LABELS: Record<string, string> = {
  PHISHING: 'Phishing', MALWARE: 'Malware', RANSOMWARE: 'Ransomware', DDOS: 'DDoS',
  BRUTE_FORCE: 'Force brute', DATA_LEAK: 'Fuite de données', VULNERABILITY_EXPLOIT: 'Exploitation de vulnérabilité',
  SUSPICIOUS_URL: 'URL suspecte', SOCIAL_ENGINEERING: 'Ingénierie sociale'
};

export const STATUS_LABELS: Record<string, string> = {
  NEW: 'Nouvelle', IN_PROGRESS: 'En cours', RESOLVED: 'Résolue', DISMISSED: 'Ignorée'
};

export const ACTIVITY_LABELS: Record<string, string> = {
  LOGIN: 'Connexion', REGISTER: 'Inscription', EMAIL_ANALYSIS: 'Analyse email', URL_CHECK: 'Vérification URL',
  PROFILE_UPDATE: 'Profil', PASSWORD_CHANGE: 'Mot de passe', SECURITY: 'Sécurité', ALERT_UPDATE: 'Alerte',
  ADMIN_ACTION: 'Administration', DATA_SYNC: 'Synchronisation', RECOMMENDATION: 'Recommandation'
};

/** Noms d'icônes (voir shared/icon.ts). */
export const ACTIVITY_ICONS: Record<string, string> = {
  LOGIN: 'key', REGISTER: 'user-plus', EMAIL_ANALYSIS: 'mail', URL_CHECK: 'link', PROFILE_UPDATE: 'pencil',
  PASSWORD_CHANGE: 'lock', SECURITY: 'shield', ALERT_UPDATE: 'siren', ADMIN_ACTION: 'sliders', DATA_SYNC: 'refresh', RECOMMENDATION: 'lightbulb'
};

export const CVSS_LABELS: Record<string, string> = {
  NETWORK: 'Réseau', ADJACENT_NETWORK: 'Réseau adjacent', ADJACENT: 'Réseau adjacent', LOCAL: 'Local', PHYSICAL: 'Physique',
  LOW: 'Faible', HIGH: 'Élevé', NONE: 'Aucun', REQUIRED: 'Requise', MEDIUM: 'Moyen', PASSIVE: 'Passive', ACTIVE: 'Active'
};

export function label(map: Record<string, string>, key: string | null | undefined): string {
  if (!key) return '—';
  return map[key] ?? key;
}

/** Catégories du système de recommandation. */
export const REC_CATEGORY_LABELS: Record<string, string> = {
  ACCOUNT: 'Compte', THREAT: 'Menaces', VULNERABILITY: 'Vulnérabilités', BEHAVIOR: 'Comportement',
  DEFENSE: 'Défense MITRE', TREND: 'Tendances'
};

export const REC_CATEGORY_ICONS: Record<string, string> = {
  ACCOUNT: 'user', THREAT: 'siren', VULNERABILITY: 'bug', BEHAVIOR: 'eye', DEFENSE: 'shield-check', TREND: 'activity'
};
