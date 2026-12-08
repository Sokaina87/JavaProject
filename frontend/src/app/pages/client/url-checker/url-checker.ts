import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../../../core/api.service';
import { UrlCheck } from '../../../core/models';
import { RiskBadge, ScoreGauge } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/**
 * Interface 4 — URL Security Checker (Membre 2) :
 * soumission des URLs, vérification de réputation, évaluation des risques, historique des vérifications.
 */
@Component({
  selector: 'cg-url-checker',
  imports: [FormsModule, DatePipe, RiskBadge, ScoreGauge, Icon, PageHeader],
  templateUrl: './url-checker.html',
  styles: `
    .url-input { position: relative; flex: 1; min-width: 240px; }
    .url-input cg-icon { position: absolute; left: 12px; top: 50%; transform: translateY(-50%); color: var(--accent); }
    .url-input input { padding: 13px 14px 13px 40px; font-family: var(--font-mono); font-size: 0.92rem; }
  `
})
export class UrlCheckerPage implements OnInit {
  private api = inject(ApiService);

  protected url = '';
  protected loading = signal(false);
  protected error = signal('');
  protected result = signal<UrlCheck | null>(null);
  protected history = signal<UrlCheck[]>([]);
  protected readonly examples = [
    'https://www.wikipedia.org',
    'http://paypal-verification-compte.xyz/login',
    'http://185.23.44.10/secure/account-update.php',
    'https://bit.ly/3xYz'
  ];
  protected readonly reputationLabels: Record<string, string> = {
    CLEAN: 'Fiable', UNKNOWN: 'Inconnue', BLACKLISTED: 'Liste noire'
  };

  ngOnInit() {
    this.loadHistory();
  }

  loadHistory() {
    this.api.urlHistory().subscribe(h => this.history.set(h));
  }

  check(value = this.url) {
    this.url = value;
    if (!value.trim()) return this.error.set('Saisissez une URL à vérifier.');
    this.loading.set(true);
    this.error.set('');
    this.api.checkUrl(value.trim()).subscribe({
      next: r => { this.result.set(r); this.loading.set(false); this.loadHistory(); },
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }

  show(c: UrlCheck) {
    this.result.set(c);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  remove(c: UrlCheck, ev: Event) {
    ev.stopPropagation();
    if (!confirm('Supprimer cette vérification de l\'historique ?')) return;
    this.api.deleteUrl(c.id).subscribe(() => {
      if (this.result()?.id === c.id) this.result.set(null);
      this.loadHistory();
    });
  }
}
