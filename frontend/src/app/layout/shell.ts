import { Component, OnDestroy, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { Icon } from '../shared/icon';
import { Chatbot } from './chatbot';

interface NavItem { path: string; label: string; icon: string; }
interface NavGroup { title: string; items: NavItem[]; }

/** Mise en page commune : barre latérale (Espace Client ou Administrateur), en-tête, chatbot. */
@Component({
  selector: 'cg-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Chatbot, Icon, DatePipe],
  templateUrl: './shell.html',
  styleUrl: './shell.scss'
})
export class Shell implements OnDestroy {
  protected auth = inject(AuthService);
  protected menuOpen = signal(false);
  protected now = signal(new Date());
  private clock = setInterval(() => this.now.set(new Date()), 1000);

  private readonly clientNav: NavGroup[] = [
    { title: 'Surveillance', items: [
      { path: '/dashboard', label: 'Tableau de bord', icon: 'dashboard' },
      { path: '/alerts', label: 'Alertes', icon: 'siren' },
      { path: '/recommendations', label: 'Recommandations', icon: 'lightbulb' }
    ] },
    { title: 'Analyse', items: [
      { path: '/email-analyzer', label: 'Email Analyzer', icon: 'mail' },
      { path: '/url-checker', label: 'URL Checker', icon: 'link' }
    ] },
    { title: 'Renseignement', items: [
      { path: '/vulnerabilities', label: 'Vulnérabilités', icon: 'bug' },
      { path: '/mitre', label: 'MITRE ATT&CK', icon: 'target' }
    ] },
    { title: 'Compte', items: [{ path: '/profile', label: 'Mon profil', icon: 'user' }] }
  ];

  private readonly adminNav: NavGroup[] = [
    { title: 'Administration', items: [
      { path: '/admin/dashboard', label: 'Supervision', icon: 'radar' },
      { path: '/admin/users', label: 'Utilisateurs', icon: 'users' },
      { path: '/admin/data-sources', label: 'Sources de données', icon: 'database' }
    ] },
    { title: 'Renseignement', items: [
      { path: '/alerts', label: 'Alertes', icon: 'siren' },
      { path: '/vulnerabilities', label: 'Vulnérabilités', icon: 'bug' },
      { path: '/mitre', label: 'MITRE ATT&CK', icon: 'target' }
    ] },
    { title: 'Compte', items: [{ path: '/admin/profile', label: 'Mon profil', icon: 'user' }] }
  ];

  protected readonly nav = computed(() => this.auth.isAdmin() ? this.adminNav : this.clientNav);
  protected readonly initials = computed(() =>
    (this.auth.user()?.fullName ?? '?').split(' ').map(p => p[0]).slice(0, 2).join('').toUpperCase());

  ngOnDestroy() {
    clearInterval(this.clock);
  }
}
