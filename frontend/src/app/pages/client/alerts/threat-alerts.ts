import { Component, OnInit, computed, inject, signal, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../../../core/api.service';
import { AuthService } from '../../../core/auth.service';
import { AlertStats, AlertStatus, ThreatAlert } from '../../../core/models';
import { CATEGORY_LABELS, RISK_COLORS, RISK_LABELS, STATUS_LABELS } from '../../../shared/labels';
import { BarItem, BarList, LabelPipe, RiskBadge, StatCard } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/**
 * Interface 7 — Threat Alerts Center (Membre 4) :
 * liste des menaces, classification des attaques, évaluation des risques, gestion des alertes.
 */
@Component({
  selector: 'cg-threat-alerts',
  imports: [FormsModule, DatePipe, RouterLink, RiskBadge, BarList, StatCard, LabelPipe, Icon, PageHeader],
  templateUrl: './threat-alerts.html',
  styles: `
    .alert-item { border: 1px solid var(--border); border-left: 3px solid var(--sev); border-radius: 8px; padding: 14px; display: flex; flex-direction: column; gap: 10px; background: var(--surface-2); transition: border-color .15s, box-shadow .15s; }
    .alert-item:hover { border-color: var(--border-strong); border-left-color: var(--sev); }
    .alert-item.selected { box-shadow: 0 0 0 1px var(--accent-border), var(--glow-sm); }
    .reco { display: flex; gap: 10px; align-items: flex-start; padding: 10px 12px; border-radius: 8px; background: var(--accent-soft); border: 1px solid var(--accent-border); }
    .reco cg-icon { color: var(--accent); margin-top: 2px; }
    .alert-item header { display: flex; justify-content: space-between; gap: 10px; align-items: flex-start; cursor: pointer; }
  `
})
export class ThreatAlertsPage implements OnInit {
  private api = inject(ApiService);
  protected auth = inject(AuthService);

  protected readonly CATEGORY_LABELS = CATEGORY_LABELS;
  protected readonly STATUS_LABELS = STATUS_LABELS;
  protected readonly RISK_LABELS = RISK_LABELS;
  protected readonly RISK_COLORS = RISK_COLORS;
  protected readonly categories = Object.keys(CATEGORY_LABELS);
  protected readonly statuses: AlertStatus[] = ['NEW', 'IN_PROGRESS', 'RESOLVED', 'DISMISSED'];
  protected readonly severities = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

  /** Filtre facultatif ?category=PHISHING (lien depuis une recommandation). */
  readonly category = input<string>();

  protected filters = { category: '', severity: '', status: '' };
  protected alerts = signal<ThreatAlert[]>([]);
  protected stats = signal<AlertStats | null>(null);
  protected expanded = signal<number | null>(null);
  protected error = signal('');

  protected categoryBars = computed<BarItem[]>(() =>
    Object.entries(this.stats()?.byCategory ?? {})
      .map(([k, v]) => ({ key: k, label: CATEGORY_LABELS[k] ?? k, value: v }))
      .sort((a, b) => b.value - a.value));

  protected severityBars = computed<BarItem[]>(() =>
    this.severities.map(k => ({ key: k, label: RISK_LABELS[k], value: this.stats()?.bySeverity[k] ?? 0, color: RISK_COLORS[k] })));

  ngOnInit() {
    const cat = this.category();
    if (cat) this.filters.category = cat;
    this.load();
  }

  load() {
    this.api.alerts(this.filters).subscribe({
      next: a => this.alerts.set(a),
      error: e => this.error.set(errorMessage(e))
    });
    this.api.alertStats().subscribe(s => this.stats.set(s));
  }

  canManage(a: ThreatAlert) {
    return !a.global || this.auth.isAdmin();
  }

  setStatus(a: ThreatAlert, status: AlertStatus) {
    this.api.updateAlertStatus(a.id, status).subscribe({
      next: () => this.load(),
      error: e => this.error.set(errorMessage(e))
    });
  }

  remove(a: ThreatAlert) {
    if (!confirm('Supprimer définitivement cette alerte ?')) return;
    this.api.deleteAlert(a.id).subscribe({
      next: () => this.load(),
      error: e => this.error.set(errorMessage(e))
    });
  }

  toggle(id: number) {
    this.expanded.set(this.expanded() === id ? null : id);
  }
}
