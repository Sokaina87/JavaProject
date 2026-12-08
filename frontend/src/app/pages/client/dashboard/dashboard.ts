import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../../../core/api.service';
import { ClientDashboard, Recommendation } from '../../../core/models';
import { ACTIVITY_ICONS, ACTIVITY_LABELS, RISK_COLORS } from '../../../shared/labels';
import { ActivityChart, LabelPipe, RiskBadge, RiskDistribution, ScoreGauge, StatCard } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/** Interface 2 — Dashboard Client (Membre 1) : statistiques, niveau de sécurité, activités récentes, accès rapide. */
@Component({
  selector: 'cg-dashboard',
  imports: [DatePipe, RouterLink, StatCard, ScoreGauge, RiskDistribution, ActivityChart, RiskBadge, LabelPipe, Icon, PageHeader],
  templateUrl: './dashboard.html',
  styles: `
    .recs { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 12px; }
    .reco-tile { display: flex; gap: 12px; padding: 14px; border-radius: 10px; color: var(--text-primary); background: var(--surface-2); border: 1px solid var(--border); border-left: 3px solid var(--sev); transition: border-color .15s, box-shadow .15s; }
    .reco-tile:hover { border-color: var(--accent-border); border-left-color: var(--sev); box-shadow: var(--glow-sm); text-shadow: none; }
    .reco-tile strong { font-size: 0.92rem; line-height: 1.35; }
    .reco-icon { width: 36px; height: 36px; border-radius: 8px; display: grid; place-items: center; flex-shrink: 0; color: var(--sev); background: color-mix(in srgb, var(--sev) 12%, transparent); border: 1px solid color-mix(in srgb, var(--sev) 40%, transparent); }
    .reco-reason { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
    .security { flex-direction: row; align-items: center; gap: 24px; }
    .quick { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; }
    .quick a {
      display: flex; flex-direction: column; gap: 4px; padding: 14px; border-radius: 10px;
      background: var(--surface-2); border: 1px solid var(--border); color: var(--text-primary);
    }
    .quick a:hover { border-color: var(--accent); box-shadow: var(--glow-sm); text-shadow: none; }
    .quick cg-icon { color: var(--accent); margin-bottom: 4px; }
    .quick small { color: var(--text-muted); font-size: 0.75rem; font-family: var(--font-mono); }
    .act-icon { width: 30px; height: 30px; border-radius: 8px; display: grid; place-items: center; flex-shrink: 0; color: var(--accent-2); background: rgba(0, 229, 255, 0.08); border: 1px solid rgba(0, 229, 255, 0.25); }
    .activity li { padding: 6px 0; border-bottom: 1px solid var(--border); }
    .activity li:last-child { border-bottom: none; }
  `
})
export class DashboardPage implements OnInit {
  private api = inject(ApiService);
  protected readonly ACTIVITY_LABELS = ACTIVITY_LABELS;
  protected readonly ACTIVITY_ICONS = ACTIVITY_ICONS;

  protected data = signal<ClientDashboard | null>(null);
  protected error = signal('');
  protected recs = signal<Recommendation[] | null>(null);
  protected readonly RISK_COLORS = RISK_COLORS;
  protected levelText = computed(() => ({
    EXCELLENT: 'Excellent — continuez ainsi !',
    BON: 'Bon — quelques améliorations possibles.',
    MOYEN: 'Moyen — des actions sont recommandées.',
    FAIBLE: 'Faible — agissez rapidement.'
  })[this.data()?.securityLevel ?? 'MOYEN']);

  ngOnInit() {
    this.api.getDashboard().subscribe({
      next: d => this.data.set(d),
      error: e => this.error.set(errorMessage(e))
    });
    this.api.recommendations().subscribe({
      next: r => this.recs.set(r.active.slice(0, 3)),
      error: () => this.recs.set([])
    });
  }
}
