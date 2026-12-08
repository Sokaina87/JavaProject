import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../../../core/api.service';
import { AdminDashboard, AdminRecommendationStats } from '../../../core/models';
import { ACTIVITY_ICONS, ACTIVITY_LABELS, REC_CATEGORY_ICONS, REC_CATEGORY_LABELS } from '../../../shared/labels';
import { ActivityChart, BarItem, BarList, LabelPipe, StatCard } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/** Interface — Admin Dashboard (Membre 5) : supervision globale de la plateforme. */
@Component({
  selector: 'cg-admin-dashboard',
  imports: [DatePipe, RouterLink, StatCard, ActivityChart, BarList, LabelPipe, Icon, PageHeader],
  templateUrl: './admin-dashboard.html'
})
export class AdminDashboardPage implements OnInit {
  private api = inject(ApiService);
  protected readonly ACTIVITY_LABELS = ACTIVITY_LABELS;
  protected readonly ACTIVITY_ICONS = ACTIVITY_ICONS;
  protected data = signal<AdminDashboard | null>(null);
  protected error = signal('');
  protected recStats = signal<AdminRecommendationStats | null>(null);
  protected readonly REC_LABELS = REC_CATEGORY_LABELS;
  protected readonly REC_ICONS = REC_CATEGORY_ICONS;
  protected readonly recCategories = Object.keys(REC_CATEGORY_LABELS);
  protected recBars = computed<BarItem[]>(() => (this.recStats()?.top ?? []).map(t => ({ key: t.key, label: t.title, value: t.users })));

  protected alertBars = computed<BarItem[]>(() => {
    const a = this.data()?.alerts;
    if (!a) return [];
    return [
      { key: 'new', label: 'Nouvelles', value: a.new },
      { key: 'progress', label: 'En cours', value: a.inProgress },
      { key: 'resolved', label: 'Résolues', value: a.resolved }
    ];
  });

  protected dataBars = computed<BarItem[]>(() => {
    const d = this.data()?.data;
    if (!d) return [];
    return [
      { key: 'cve', label: 'Vulnérabilités (CVE)', value: d.vulnerabilities },
      { key: 'mitre', label: 'Techniques MITRE', value: d.mitreTechniques },
      { key: 'bl', label: 'Domaines en liste noire', value: d.blacklistedDomains }
    ];
  });

  ngOnInit() {
    this.load();
  }

  load() {
    this.api.adminDashboard().subscribe({
      next: d => this.data.set(d),
      error: e => this.error.set(errorMessage(e))
    });
    this.api.adminRecommendationStats().subscribe({ next: s => this.recStats.set(s), error: () => this.recStats.set(null) });
  }
}
