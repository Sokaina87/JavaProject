export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type Role = 'CLIENT' | 'ADMIN';
export type AlertStatus = 'NEW' | 'IN_PROGRESS' | 'RESOLVED' | 'DISMISSED';

export interface User {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  phone: string | null;
  company: string | null;
  jobTitle: string | null;
  language: string;
  theme: 'dark' | 'light';
  emailNotifications: boolean;
  alertNotifications: boolean;
  twoFactorEnabled: boolean;
  enabled: boolean;
  createdAt: string;
  lastLogin: string | null;
  passwordChangedAt: string | null;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface ActivityLog {
  id: number;
  userEmail: string;
  type: string;
  description: string;
  createdAt: string;
}

export interface SecurityOverview {
  score: number;
  twoFactorEnabled: boolean;
  passwordChangedAt: string | null;
  lastLogin: string | null;
  recommendations: string[];
  history: ActivityLog[];
}

export interface EmailAnalysis {
  id: number;
  sender: string;
  subject: string;
  body: string;
  riskScore: number;
  verdict: 'SAFE' | 'SUSPICIOUS' | 'PHISHING';
  riskLevel: RiskLevel;
  indicators: string[];
  extractedLinks: string[];
  recommendations: string[];
  createdAt: string;
}

export interface UrlCheck {
  id: number;
  url: string;
  domain: string;
  riskScore: number;
  verdict: 'SAFE' | 'SUSPICIOUS' | 'MALICIOUS';
  riskLevel: RiskLevel;
  reputation: 'CLEAN' | 'UNKNOWN' | 'BLACKLISTED';
  reputationSource: string;
  https: boolean;
  indicators: string[];
  recommendations: string[];
  createdAt: string;
}

export interface Vulnerability {
  id: number;
  cveId: string;
  title: string;
  description: string;
  severity: RiskLevel;
  cvssScore: number;
  cvssVector: string | null;
  cvssVersion: string | null;
  attackVector: string | null;
  attackComplexity: string | null;
  privilegesRequired: string | null;
  userInteraction: string | null;
  confidentialityImpact: string | null;
  integrityImpact: string | null;
  availabilityImpact: string | null;
  cweId: string | null;
  vendor: string | null;
  product: string | null;
  publishedDate: string | null;
  lastModifiedDate: string | null;
  source: string;
  affectedSystems: string[];
  solutions: string[];
  referenceUrls: string[];
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface VulnerabilityDetails {
  vulnerability: Vulnerability;
  priorityActions: string[];
  nvdUrl: string;
}

export interface VulnerabilityStats {
  total: number;
  bySeverity: Record<string, number>;
  vendors: string[];
  latest: Vulnerability[];
}

export interface ThreatAlert {
  id: number;
  title: string;
  description: string;
  category: string;
  severity: RiskLevel;
  riskScore: number;
  status: AlertStatus;
  source: string;
  mitreTechniqueId: string | null;
  relatedCveId: string | null;
  recommendation: string;
  global: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface AlertStats {
  total: number;
  open: number;
  byCategory: Record<string, number>;
  bySeverity: Record<string, number>;
  byStatus: Record<string, number>;
  averageRisk: number;
}

export interface MitreTactic {
  id: string;
  name: string;
  nameFr: string;
  description: string;
  techniqueCount: number;
  url: string;
}

export interface MitreTechnique {
  id: string;
  name: string;
  description: string;
  detection: string | null;
  tacticIds: string[];
  platforms: string[];
  examples: string[];
  mitigations: string[];
  url: string;
}

export interface MitreTechniqueDetails {
  technique: MitreTechnique;
  tactics: { id: string; name: string; nameFr: string }[];
}

export interface DailyActivity {
  date: string;
  emails: number;
  urls: number;
  logins?: number;
}

export interface ClientDashboard {
  user: User;
  stats: { emailsAnalyzed: number; urlsChecked: number; threatsDetected: number; openAlerts: number };
  securityScore: number;
  securityLevel: 'EXCELLENT' | 'BON' | 'MOYEN' | 'FAIBLE';
  accountScore: number;
  riskDistribution: Record<string, number>;
  weeklyActivity: DailyActivity[];
  recentActivities: ActivityLog[];
  latestAlerts: ThreatAlert[];
  latestCriticalCves: Vulnerability[];
}

export interface DataSource {
  id: number;
  name: string;
  type: 'NVD' | 'PHISHTANK' | 'MITRE' | 'CUSTOM';
  url: string | null;
  description: string | null;
  enabled: boolean;
  syncIntervalHours: number;
  lastSync: string | null;
  status: 'ACTIVE' | 'ERROR' | 'DISABLED' | 'NEVER_SYNCED' | 'SYNCING';
  lastMessage: string | null;
  recordsCount: number;
  hasApiKey: boolean;
  createdAt: string;
}

export interface AdminDashboard {
  users: { total: number; clients: number; admins: number; active: number; disabled: number; newThisWeek: number };
  analyses: { emailsTotal: number; urlsTotal: number; emailsThisWeek: number; urlsThisWeek: number; threatsDetected: number };
  alerts: { total: number; new: number; inProgress: number; resolved: number; critical: number };
  data: {
    vulnerabilities: number; criticalVulnerabilities: number; mitreTechniques: number;
    blacklistedDomains: number; sourcesActive: number; sourcesTotal: number;
  };
  dailyActivity: DailyActivity[];
  sources: DataSource[];
  recentActivities: ActivityLog[];
  adminEvents: ActivityLog[];
}

export interface ChatMessage {
  from: 'user' | 'bot';
  text: string;
  suggestions?: string[];
  /** Moteur qui a produit la réponse : gemini (IA générative) ou local (règles). */
  engine?: 'gemini' | 'local';
}

export interface ChatReply {
  reply: string;
  suggestions: string[];
  engine: 'gemini' | 'local';
  model: string | null;
}

export interface ChatStatus {
  engine: 'gemini' | 'local';
  model: string | null;
}

// ---- Système de recommandation
export type RecommendationCategory = 'ACCOUNT' | 'THREAT' | 'VULNERABILITY' | 'BEHAVIOR' | 'DEFENSE' | 'TREND';

export interface Recommendation {
  key: string;
  category: RecommendationCategory;
  title: string;
  description: string | null;
  reason: string | null;
  priority: number;
  level: RiskLevel;
  actions: string[];
  link: string | null;
  linkParams: Record<string, string>;
  icon: string;
  source: string | null;
  autoResolve: boolean;
  status: 'ACTIVE' | 'DONE' | 'DISMISSED';
  decidedAt: string | null;
}

export interface RecommendationReport {
  protectionIndex: number;
  completionRate: number;
  active: Recommendation[];
  history: Recommendation[];
  byCategory: Record<string, number>;
  technologies: string[];
  suggestedTechnologies: string[];
  generatedAt: string;
}

export interface AdminRecommendationStats {
  usersAnalyzed: number;
  activeTotal: number;
  applied: number;
  dismissed: number;
  adoptionRate: number;
  byCategory: Record<string, number>;
  top: { key: string; title: string; category: string; users: number }[];
}
