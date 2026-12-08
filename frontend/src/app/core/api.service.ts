import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  AdminDashboard, AdminRecommendationStats, AlertStats, ChatReply, ChatStatus, AlertStatus, ClientDashboard, DataSource, EmailAnalysis, MitreTactic,
  MitreTechnique, MitreTechniqueDetails, Page, SecurityOverview, ThreatAlert, UrlCheck, User,
  Vulnerability, VulnerabilityDetails, VulnerabilityStats, RecommendationReport
} from './models';

const API = '/api';

/** Point d'accès unique à l'API REST Spring Boot. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);

  // ---- Profil
  getProfile() { return this.http.get<User>(`${API}/profile`); }
  updateProfile(body: Partial<User>) { return this.http.put<User>(`${API}/profile`, body); }
  changePassword(currentPassword: string, newPassword: string) {
    return this.http.put<{ message: string }>(`${API}/profile/password`, { currentPassword, newPassword });
  }
  updatePreferences(body: Partial<User>) { return this.http.put<User>(`${API}/profile/preferences`, body); }
  getSecurity() { return this.http.get<SecurityOverview>(`${API}/profile/security`); }
  updateSecurity(twoFactorEnabled: boolean) { return this.http.put<User>(`${API}/profile/security`, { twoFactorEnabled }); }

  // ---- Dashboard client
  getDashboard() { return this.http.get<ClientDashboard>(`${API}/dashboard`); }

  // ---- Email Analyzer
  analyzeEmail(sender: string, subject: string, body: string) {
    return this.http.post<EmailAnalysis>(`${API}/emails/analyze`, { sender, subject, body });
  }
  emailHistory() { return this.http.get<EmailAnalysis[]>(`${API}/emails`); }
  deleteEmail(id: number) { return this.http.delete<void>(`${API}/emails/${id}`); }

  // ---- URL Checker
  checkUrl(url: string) { return this.http.post<UrlCheck>(`${API}/urls/check`, { url }); }
  urlHistory() { return this.http.get<UrlCheck[]>(`${API}/urls`); }
  deleteUrl(id: number) { return this.http.delete<void>(`${API}/urls/${id}`); }

  // ---- Vulnérabilités
  searchVulnerabilities(filters: Record<string, string | number | null | undefined>) {
    let params = new HttpParams();
    Object.entries(filters).forEach(([k, v]) => {
      if (v !== null && v !== undefined && v !== '') params = params.set(k, String(v));
    });
    return this.http.get<Page<Vulnerability>>(`${API}/vulnerabilities`, { params });
  }
  vulnerabilityStats() { return this.http.get<VulnerabilityStats>(`${API}/vulnerabilities/stats`); }
  vulnerability(cveId: string) { return this.http.get<VulnerabilityDetails>(`${API}/vulnerabilities/${cveId}`); }

  // ---- Alertes
  alerts(filters: { category?: string; severity?: string; status?: string } = {}) {
    let params = new HttpParams();
    Object.entries(filters).forEach(([k, v]) => { if (v) params = params.set(k, v); });
    return this.http.get<ThreatAlert[]>(`${API}/alerts`, { params });
  }
  alertStats() { return this.http.get<AlertStats>(`${API}/alerts/stats`); }
  updateAlertStatus(id: number, status: AlertStatus) {
    return this.http.patch<ThreatAlert>(`${API}/alerts/${id}/status`, { status });
  }
  deleteAlert(id: number) { return this.http.delete<void>(`${API}/alerts/${id}`); }

  // ---- MITRE ATT&CK
  tactics() { return this.http.get<MitreTactic[]>(`${API}/mitre/tactics`); }
  techniquesByTactic(id: string) { return this.http.get<MitreTechnique[]>(`${API}/mitre/tactics/${id}/techniques`); }
  searchTechniques(q: string) {
    return this.http.get<MitreTechnique[]>(`${API}/mitre/techniques`, { params: new HttpParams().set('q', q) });
  }
  technique(id: string) { return this.http.get<MitreTechniqueDetails>(`${API}/mitre/techniques/${id}`); }

  // ---- Système de recommandation
  recommendations() { return this.http.get<RecommendationReport>(`${API}/recommendations`); }
  recommendationFeedback(key: string, status: 'DONE' | 'DISMISSED') {
    return this.http.put<RecommendationReport>(`${API}/recommendations/${encodeURIComponent(key)}/feedback`, { status });
  }
  restoreRecommendation(key: string) {
    return this.http.delete<RecommendationReport>(`${API}/recommendations/${encodeURIComponent(key)}/feedback`);
  }
  updateTechnologies(technologies: string[]) {
    return this.http.put<RecommendationReport>(`${API}/recommendations/technologies`, { technologies });
  }
  adminRecommendationStats() { return this.http.get<AdminRecommendationStats>(`${API}/admin/recommendations/stats`); }

  // ---- Chatbot
  chat(message: string, history: { role: 'user' | 'model'; text: string }[] = []) {
    return this.http.post<ChatReply>(`${API}/chat`, { message, history });
  }
  chatStatus() { return this.http.get<ChatStatus>(`${API}/chat/status`); }

  // ---- Administration
  adminDashboard() { return this.http.get<AdminDashboard>(`${API}/admin/dashboard`); }
  adminUsers(q = '', role = '', enabled = '') {
    let params = new HttpParams();
    if (q) params = params.set('q', q);
    if (role) params = params.set('role', role);
    if (enabled) params = params.set('enabled', enabled);
    return this.http.get<User[]>(`${API}/admin/users`, { params });
  }
  createUser(body: { fullName: string; email: string; password: string; role: string; company: string }) {
    return this.http.post<User>(`${API}/admin/users`, body);
  }
  updateUser(id: number, body: { fullName?: string; role?: string; enabled?: boolean; company?: string }) {
    return this.http.put<User>(`${API}/admin/users/${id}`, body);
  }
  deleteUser(id: number) { return this.http.delete<void>(`${API}/admin/users/${id}`); }

  dataSources() { return this.http.get<DataSource[]>(`${API}/admin/data-sources`); }
  createDataSource(body: Partial<DataSource> & { apiKey?: string }) {
    return this.http.post<DataSource>(`${API}/admin/data-sources`, body);
  }
  updateDataSource(id: number, body: Partial<DataSource> & { apiKey?: string }) {
    return this.http.put<DataSource>(`${API}/admin/data-sources/${id}`, body);
  }
  deleteDataSource(id: number) { return this.http.delete<void>(`${API}/admin/data-sources/${id}`); }
  syncDataSource(id: number) { return this.http.post<DataSource>(`${API}/admin/data-sources/${id}/sync`, {}); }
}

/** Extrait le message d'erreur renvoyé par l'API. */
export function errorMessage(err: unknown): string {
  const e = err as { error?: { message?: string }; status?: number };
  if (e?.status === 0) return 'Impossible de joindre le serveur. Vérifiez que le backend est démarré.';
  return e?.error?.message ?? 'Une erreur est survenue';
}
