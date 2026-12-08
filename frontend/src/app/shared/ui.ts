import { Component, Pipe, PipeTransform, computed, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { DailyActivity } from '../core/models';
import { RISK_COLORS, RISK_ICONS, RISK_LABELS, VERDICT_LABELS, VERDICT_LEVEL, label } from './labels';
import { Icon } from './icon';

/* ------------------------------------------------------------------ Pipes */

/** Traduit une valeur d'énumération : {{ value | label:CATEGORY_LABELS }} */
@Pipe({ name: 'label' })
export class LabelPipe implements PipeTransform {
  transform(value: string | null | undefined, map: Record<string, string>): string {
    return label(map, value);
  }
}

/**
 * Mise en forme Markdown légère des réponses du chatbot (moteur local et Gemini) :
 * titres, **gras**, *italique*, `code`, listes à puces ou numérotées, liens. Le HTML est échappé d'abord,
 * et Angular assainit encore le résultat injecté via [innerHTML].
 */
@Pipe({ name: 'chatFormat' })
export class ChatFormatPipe implements PipeTransform {
  transform(text: string): string {
    const esc = text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    return esc
      .replace(/\r\n/g, '\n')
      .replace(/^```.*$/gm, '')
      .replace(/^#{1,6}\s+(.+)$/gm, '<strong>$1</strong>')
      .replace(/^\s*[-*•]\s+(.*)$/gm, '<span class="li">• $1</span>')
      .replace(/^\s*(\d+)[.)]\s+(.*)$/gm, '<span class="li"><b>$1.</b> $2</span>')
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/(^|[^*\w])\*(?!\s)([^*\n]+?)\*(?!\w)/g, '$1<em>$2</em>')
      .replace(/`([^`\n]+)`/g, '<code>$1</code>')
      .replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, '<a href="$2" target="_blank" rel="noopener">$1</a>')
      .replace(/(^|[\s(])(https?:\/\/[^\s<)]+)/g, '$1<a href="$2" target="_blank" rel="noopener">$2</a>')
      .replace(/\n{3,}/g, '\n\n')
      .replace(/<\/span>\n/g, '</span>')
      .replace(/\n/g, '<br>');
  }
}

/* ------------------------------------------------------------- Badges */

/** Badge de niveau de risque : couleur de statut + icône + libellé (jamais la couleur seule). */
@Component({
  selector: 'cg-risk-badge',
  imports: [Icon],
  template: `
    <span class="badge risk" [style.borderColor]="color()" [style.color]="color()">
      <cg-icon [name]="icon()" [size]="13" [stroke]="2.4" />
      <span class="txt">{{ text() }}</span>
    </span>`,
  styles: `
    .risk { background: color-mix(in srgb, currentColor 10%, transparent); }
    .txt { color: var(--text-primary); }
  `
})
export class RiskBadge {
  readonly level = input<string>('LOW');
  /** Si fourni, affiche le verdict (Sûr / Suspect / Phishing…) au lieu du niveau. */
  readonly verdict = input<string | null>(null);
  protected readonly effectiveLevel = computed(() => this.verdict() ? (VERDICT_LEVEL[this.verdict()!] ?? 'LOW') : this.level());
  protected readonly color = computed(() => RISK_COLORS[this.effectiveLevel()] ?? 'var(--text-muted)');
  protected readonly icon = computed(() => RISK_ICONS[this.effectiveLevel()] ?? '');
  protected readonly text = computed(() =>
    this.verdict() ? label(VERDICT_LABELS, this.verdict()) : label(RISK_LABELS, this.level()));
}

/* -------------------------------------------------------------- Jauge */

/** Jauge circulaire de score (0-100). `inverse` = un score élevé est dangereux (score de risque). */
@Component({
  selector: 'cg-score-gauge',
  template: `
    <div class="gauge" [style.width.px]="size()" [style.height.px]="size()" role="img"
         [attr.aria-label]="caption() + ' : ' + value() + ' sur 100'">
      <svg [attr.viewBox]="'0 0 120 120'">
        <circle cx="60" cy="60" r="57" fill="none" stroke="var(--border)" stroke-width="1" stroke-dasharray="2 4"/>
        <circle cx="60" cy="60" r="48" fill="none" stroke="var(--surface-3)" stroke-width="8"/>
        <circle class="arc" cx="60" cy="60" r="48" fill="none" [attr.stroke]="color()" stroke-width="8" stroke-linecap="round"
                [attr.stroke-dasharray]="dash()" transform="rotate(-90 60 60)" [style.filter]="'drop-shadow(0 0 5px ' + color() + ')'"/>
        <circle cx="60" cy="60" r="39" fill="none" stroke="var(--border)" stroke-width="1"/>
      </svg>
      <div class="gauge-center">
        <strong>{{ value() }}</strong>
        <span>{{ caption() }}</span>
      </div>
    </div>`,
  styles: `
    .gauge { position: relative; }
    svg { width: 100%; height: 100%; }
    circle { transition: stroke-dasharray .6s ease; }
    .gauge-center { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; }
    strong { font-family: var(--font-mono); font-size: 1.9rem; line-height: 1; }
    span { font-family: var(--font-mono); font-size: 0.62rem; text-transform: uppercase; letter-spacing: 0.06em; color: var(--text-secondary); margin-top: 5px; text-align: center; max-width: 72%; }
  `
})
export class ScoreGauge {
  readonly value = input(0);
  readonly caption = input('/ 100');
  readonly size = input(140);
  readonly inverse = input(false);
  protected readonly dash = computed(() => {
    const c = 2 * Math.PI * 48;
    return `${(Math.max(0, Math.min(100, this.value())) / 100) * c} ${c}`;
  });
  protected readonly color = computed(() => {
    const v = this.inverse() ? 100 - this.value() : this.value();
    if (v >= 80) return 'var(--status-good)';
    if (v >= 55) return 'var(--status-warning)';
    if (v >= 30) return 'var(--status-serious)';
    return 'var(--status-critical)';
  });
}

/* ---------------------------------------------------------- Graphiques */

export interface BarItem { key: string; label: string; value: number; color?: string; }

/**
 * Barres horizontales (une seule série : magnitude par catégorie).
 * Les couleurs de statut ne sont utilisées que pour les niveaux de risque, avec libellé visible.
 */
@Component({
  selector: 'cg-bar-list',
  template: `
    @if (total() === 0) {
      <p class="empty">Aucune donnée</p>
    } @else {
      <div class="bars">
        @for (item of items(); track item.key) {
          <div class="bar-row" [title]="item.label + ' : ' + item.value">
            <span class="bar-label">{{ item.label }}</span>
            <div class="bar-track">
              <div class="bar-fill" [style.width.%]="(item.value / max()) * 100"
                   [style.background]="item.color ?? 'var(--series-1)'"></div>
            </div>
            <span class="bar-value">{{ item.value }}</span>
          </div>
        }
      </div>
    }`,
  styles: `
    .bars { display: flex; flex-direction: column; gap: 10px; }
    .bar-row { display: grid; grid-template-columns: minmax(90px, 38%) 1fr 36px; align-items: center; gap: 10px; }
    .bar-label { font-size: 0.85rem; color: var(--text-secondary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .bar-track { height: 10px; }
    .bar-fill { height: 100%; border-radius: 0 4px 4px 0; min-width: 2px; transition: width .4s ease; }
    .bar-value { font-family: var(--font-mono); font-size: 0.82rem; font-variant-numeric: tabular-nums; text-align: right; color: var(--text-primary); }
  `
})
export class BarList {
  readonly items = input<BarItem[]>([]);
  protected readonly max = computed(() => Math.max(1, ...this.items().map(i => i.value)));
  protected readonly total = computed(() => this.items().reduce((s, i) => s + i.value, 0));
}

/** Barre segmentée de répartition par niveau de risque (légende + libellés). */
@Component({
  selector: 'cg-risk-distribution',
  template: `
    @if (total() === 0) {
      <p class="empty">Aucune analyse pour le moment</p>
    } @else {
      <div class="seg-bar" role="img" [attr.aria-label]="aria()">
        @for (s of segments(); track s.key) {
          @if (s.value > 0) {
            <div class="seg" [style.flexGrow]="s.value" [style.background]="s.color"
                 [title]="s.label + ' : ' + s.value + ' (' + s.pct + ' %)'"></div>
          }
        }
      </div>
      <div class="legend">
        @for (s of segments(); track s.key) {
          <span><i [style.background]="s.color"></i>{{ s.label }} · <strong>{{ s.value }}</strong> ({{ s.pct }} %)</span>
        }
      </div>
    }`,
  styles: `
    .seg-bar { display: flex; gap: 2px; height: 14px; }
    .seg { border-radius: 4px; min-width: 4px; }
    .legend { margin-top: 12px; }
  `
})
export class RiskDistribution {
  readonly data = input<Record<string, number>>({});
  protected readonly total = computed(() => Object.values(this.data()).reduce((a, b) => a + b, 0));
  protected readonly segments = computed(() => ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map(k => {
    const value = this.data()[k] ?? 0;
    return { key: k, label: RISK_LABELS[k], value, color: RISK_COLORS[k], pct: this.total() ? Math.round(value * 100 / this.total()) : 0 };
  }));
  protected readonly aria = computed(() => this.segments().map(s => `${s.label} ${s.value}`).join(', '));
}

/**
 * Colonnes groupées : activité quotidienne (emails analysés vs URLs vérifiées).
 * Deux séries → légende ; infobulle au survol ; vue tableau pour l'accessibilité.
 */
@Component({
  selector: 'cg-activity-chart',
  imports: [DatePipe],
  template: `
    <div class="row between">
      <div class="legend">
        <span><i style="background: var(--series-1)"></i>Emails analysés</span>
        <span><i style="background: var(--series-2)"></i>URLs vérifiées</span>
      </div>
      <button class="btn ghost sm" type="button" (click)="showTable.set(!showTable())">
        {{ showTable() ? 'Graphique' : 'Tableau' }}
      </button>
    </div>
    @if (showTable()) {
      <table>
        <thead><tr><th>Jour</th><th>Emails</th><th>URLs</th></tr></thead>
        <tbody>
          @for (d of data(); track d.date) {
            <tr><td>{{ d.date | date:'EEE d MMM' }}</td><td>{{ d.emails }}</td><td>{{ d.urls }}</td></tr>
          }
        </tbody>
      </table>
    } @else {
      <div class="chart" (mouseleave)="hover.set(null)">
        <div class="grid-lines">
          <span>{{ max() }}</span><span>{{ half() }}</span><span>0</span>
        </div>
        <div class="cols">
          @for (d of data(); track d.date; let i = $index) {
            <div class="col" (mouseenter)="hover.set(i)">
              <div class="pair">
                <div class="b" [style.height.%]="(d.emails / max()) * 100" style="background: var(--series-1)"></div>
                <div class="b" [style.height.%]="(d.urls / max()) * 100" style="background: var(--series-2)"></div>
              </div>
              <span class="x">{{ d.date | date:'EEE' }}</span>
              @if (hover() === i) {
                <div class="viz-tooltip" style="left: 50%; top: 0">
                  <strong>{{ d.date | date:'EEEE d MMM' }}</strong><br>
                  Emails : {{ d.emails }} · URLs : {{ d.urls }}
                </div>
              }
            </div>
          }
        </div>
      </div>
    }`,
  styles: `
    .chart { position: relative; height: 190px; display: grid; grid-template-columns: 28px 1fr; gap: 8px; margin-top: 10px; }
    .grid-lines { display: flex; flex-direction: column; justify-content: space-between; font-size: 0.72rem; color: var(--text-muted); padding-bottom: 20px; text-align: right; }
    .cols { display: flex; gap: 6px; align-items: stretch; border-bottom: 1px solid var(--border); }
    .col { flex: 1; position: relative; display: flex; flex-direction: column; justify-content: flex-end; cursor: default; }
    .col:hover { background: var(--accent-soft); border-radius: 6px 6px 0 0; }
    .grid-lines, .x { font-family: var(--font-mono); }
    .pair { flex: 1; display: flex; align-items: flex-end; justify-content: center; gap: 2px; padding: 0 18%; }
    .b { flex: 1; max-width: 18px; border-radius: 4px 4px 0 0; min-height: 0; transition: height .4s ease; }
    .x { font-size: 0.72rem; color: var(--text-muted); text-align: center; height: 20px; line-height: 20px; transform: translateY(20px); position: absolute; bottom: 0; left: 0; right: 0; }
    .cols { margin-bottom: 20px; }
  `
})
export class ActivityChart {
  readonly data = input<DailyActivity[]>([]);
  protected readonly showTable = signal(false);
  protected readonly hover = signal<number | null>(null);
  protected readonly max = computed(() => Math.max(2, ...this.data().flatMap(d => [d.emails, d.urls])));
  protected readonly half = computed(() => Math.round(this.max() / 2));
}

/** Indicateur numérique simple (pas de graphique : un seul chiffre clé). */
@Component({
  selector: 'cg-stat-card',
  imports: [Icon],
  template: `
    <div class="card stat-card">
      <div class="icon"><cg-icon [name]="icon()" [size]="22" /></div>
      <div>
        <div class="value">{{ value() }}</div>
        <div class="label">{{ label() }}</div>
      </div>
    </div>`
})
export class StatCard {
  /** Nom d'icône (voir shared/icon.ts). */
  readonly icon = input('activity');
  readonly value = input<number | string>(0);
  readonly label = input('');
}
