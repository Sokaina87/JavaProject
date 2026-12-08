import { Routes } from '@angular/router';
import { adminGuard, authGuard, clientGuard, guestGuard } from './core/guards';
import { Shell } from './layout/shell';

/**
 * Répartition des interfaces (cf. document de projet) :
 *  Membre 1 : Profil client, Dashboard client
 *  Membre 2 : Email Analyzer, URL Security Checker
 *  Membre 3 : Vulnerability Explorer, Vulnerability Details
 *  Membre 4 : Threat Alerts Center, MITRE ATT&CK Explorer
 *  Membre 5 : Admin Profile, Admin Dashboard
 *  Membre 6 : Users Management, Data Sources
 */
export const routes: Routes = [
  { path: 'login', canActivate: [guestGuard], loadComponent: () => import('./pages/auth/login').then(m => m.LoginPage) },
  { path: 'register', canActivate: [guestGuard], loadComponent: () => import('./pages/auth/register').then(m => m.RegisterPage) },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      // ---- Espace Client
      { path: 'dashboard', canActivate: [clientGuard], title: 'Tableau de bord', loadComponent: () => import('./pages/client/dashboard/dashboard').then(m => m.DashboardPage) },
      { path: 'profile', canActivate: [clientGuard], title: 'Mon profil', loadComponent: () => import('./pages/client/profile/profile').then(m => m.ProfilePage) },
      { path: 'recommendations', canActivate: [clientGuard], title: 'Recommandations', loadComponent: () => import('./pages/client/recommendations/recommendations').then(m => m.RecommendationsPage) },
      { path: 'email-analyzer', canActivate: [clientGuard], title: 'Email Analyzer', loadComponent: () => import('./pages/client/email-analyzer/email-analyzer').then(m => m.EmailAnalyzerPage) },
      { path: 'url-checker', canActivate: [clientGuard], title: 'URL Security Checker', loadComponent: () => import('./pages/client/url-checker/url-checker').then(m => m.UrlCheckerPage) },
      // ---- Pages partagées (client et administrateur)
      { path: 'vulnerabilities', title: 'Vulnerability Explorer', loadComponent: () => import('./pages/client/vulnerabilities/vulnerability-explorer').then(m => m.VulnerabilityExplorerPage) },
      { path: 'vulnerabilities/:cveId', title: 'Détails de la vulnérabilité', loadComponent: () => import('./pages/client/vulnerabilities/vulnerability-details').then(m => m.VulnerabilityDetailsPage) },
      { path: 'alerts', title: 'Threat Alerts Center', loadComponent: () => import('./pages/client/alerts/threat-alerts').then(m => m.ThreatAlertsPage) },
      { path: 'mitre', title: 'MITRE ATT&CK Explorer', loadComponent: () => import('./pages/client/mitre/mitre-explorer').then(m => m.MitreExplorerPage) },
      // ---- Espace Administrateur
      { path: 'admin/dashboard', canActivate: [adminGuard], title: 'Supervision', loadComponent: () => import('./pages/admin/admin-dashboard/admin-dashboard').then(m => m.AdminDashboardPage) },
      { path: 'admin/profile', canActivate: [adminGuard], title: 'Profil administrateur', loadComponent: () => import('./pages/admin/admin-profile/admin-profile').then(m => m.AdminProfilePage) },
      { path: 'admin/users', canActivate: [adminGuard], title: 'Gestion des utilisateurs', loadComponent: () => import('./pages/admin/users/users-management').then(m => m.UsersManagementPage) },
      { path: 'admin/data-sources', canActivate: [adminGuard], title: 'Sources de données', loadComponent: () => import('./pages/admin/data-sources/data-sources').then(m => m.DataSourcesPage) },
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' }
    ]
  },
  { path: '**', redirectTo: '' }
];
