import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../../../core/api.service';
import { Recommendation, RecommendationReport } from '../../../core/models';
import { REC_CATEGORY_ICONS, REC_CATEGORY_LABELS, RISK_COLORS } from '../../../shared/labels';
import { RiskBadge, ScoreGauge, StatCard } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/**
 * Système de recommandation personnalisé :
 * indice de protection, parc technologique (ciblage CVE), plan d'action priorisé et historique des décisions.
 */
@Component({
  selector: 'cg-recommendations',
  imports: [FormsModule, DatePipe, RouterLink, RiskBadge, ScoreGauge, StatCard, Icon, PageHeader],
  templateUrl: './recommendations.html',
  styleUrl: './recommendations.scss'
})
export class RecommendationsPage implements OnInit {
  private api = inject(ApiService);

  protected readonly CAT_LABELS = REC_CATEGORY_LABELS;
  protected readonly CAT_ICONS = REC_CATEGORY_ICONS;
  protected readonly RISK_COLORS = RISK_COLORS;
  protected readonly categories = Object.keys(REC_CATEGORY_LABELS);

  protected report = signal<RecommendationReport | null>(null);
  protected error = signal('');
  protected message = signal('');
  protected busy = signal<string | null>(null);
  protected filter = signal<string>('ALL');
  protected expanded = signal<ReadonlySet<string>>(new Set());
  protected showHistory = signal(false);
  protected showAll = signal(false);
  protected readonly PAGE = 8;
  protected newTech = '';

  protected visible = computed(() => {
    const r = this.report();
    if (!r) return [];
    const f = this.filter();
    return f === 'ALL' ? r.active : r.active.filter(x => x.category === f);
  });

  protected shown = computed(() => this.showAll() ? this.visible() : this.visible().slice(0, this.PAGE));

  protected urgent = computed(() => this.report()?.active.filter(r => r.priority >= 80).length ?? 0);
  protected applied = computed(() => this.report()?.history.filter(r => r.status === 'DONE').length ?? 0);

  protected suggestions = computed(() => {
    const r = this.report();
    return r ? r.suggestedTechnologies.filter(t => !r.technologies.includes(t)) : [];
  });

  protected posture = computed(() => {
    const i = this.report()?.protectionIndex ?? 0;
    if (i >= 80) return { label: 'Excellente posture', text: 'Votre exposition est faible. Continuez à appliquer les recommandations restantes.' };
    if (i >= 60) return { label: 'Bonne posture', text: 'Quelques actions renforceraient encore votre protection.' };
    if (i >= 40) return { label: 'Posture à renforcer', text: 'Plusieurs actions prioritaires réduiraient nettement votre exposition.' };
    return { label: 'Exposition élevée', text: 'Commencez par les recommandations urgentes, en haut de la liste.' };
  });

  ngOnInit() {
    this.load();
  }

  load() {
    this.error.set('');
    this.api.recommendations().subscribe({
      next: r => this.report.set(r),
      error: e => this.error.set(errorMessage(e))
    });
  }

  toggle(key: string) {
    const s = new Set(this.expanded());
    if (s.has(key)) s.delete(key); else s.add(key);
    this.expanded.set(s);
  }

  decide(r: Recommendation, status: 'DONE' | 'DISMISSED') {
    this.busy.set(r.key);
    this.api.recommendationFeedback(r.key, status).subscribe({
      next: rep => {
        this.busy.set(null);
        this.report.set(rep);
        this.flash(status === 'DONE' ? 'Recommandation marquée comme appliquée. Bien joué !' : 'Recommandation ignorée.');
      },
      error: e => { this.busy.set(null); this.error.set(errorMessage(e)); }
    });
  }

  restore(r: Recommendation) {
    this.busy.set(r.key);
    this.api.restoreRecommendation(r.key).subscribe({
      next: rep => { this.busy.set(null); this.report.set(rep); this.flash('Recommandation remise dans le plan d\'action.'); },
      error: e => { this.busy.set(null); this.error.set(errorMessage(e)); }
    });
  }

  addTech(value: string = this.newTech) {
    const t = value.trim().toLowerCase();
    const r = this.report();
    if (!r || t.length < 2 || r.technologies.includes(t)) { this.newTech = ''; return; }
    this.saveTech([...r.technologies, t]);
    this.newTech = '';
  }

  removeTech(t: string) {
    const r = this.report();
    if (r) this.saveTech(r.technologies.filter(x => x !== t));
  }

  count(cat: string): number {
    return this.report()?.byCategory[cat] ?? 0;
  }

  private saveTech(list: string[]) {
    this.busy.set('tech');
    this.api.updateTechnologies(list).subscribe({
      next: rep => { this.busy.set(null); this.report.set(rep); this.flash('Parc technologique mis à jour : recommandations recalculées.'); },
      error: e => { this.busy.set(null); this.error.set(errorMessage(e)); }
    });
  }

  private flash(msg: string) {
    this.message.set(msg);
    setTimeout(() => this.message.set(''), 4000);
  }
}
