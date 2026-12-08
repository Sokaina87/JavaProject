import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../../../core/api.service';
import { MitreTactic, MitreTechnique, MitreTechniqueDetails } from '../../../core/models';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/**
 * Interface 8 — MITRE ATT&CK Explorer (Membre 4) :
 * exploration des tactiques, des techniques, informations sur les attaques, mesures de protection.
 */
@Component({
  selector: 'cg-mitre-explorer',
  imports: [FormsModule, Icon, PageHeader],
  templateUrl: './mitre-explorer.html',
  styles: `
    .tactics { display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 10px; }
    .tactic {
      text-align: left; font: inherit; color: var(--text-primary); cursor: pointer;
      background: var(--surface-2); border: 1px solid var(--border); border-radius: 10px; padding: 12px;
      display: flex; flex-direction: column; gap: 4px;
    }
    .tactic:hover, .tactic.active { border-color: var(--accent); }
    .tactic.active { background: var(--accent-soft); box-shadow: var(--glow-sm); }
    .tactic small { color: var(--text-muted); font-family: var(--font-mono); font-size: 0.7rem; }
    .tactic strong { font-size: 0.88rem; }
    .tactic .count { color: var(--accent); }
    .layout { display: grid; grid-template-columns: minmax(260px, 1fr) 2fr; gap: 16px; align-items: start; }
    @media (max-width: 900px) { .layout { grid-template-columns: 1fr; } }
    .tech { text-align: left; font: inherit; color: var(--text-primary); cursor: pointer; background: none; border: none; border-bottom: 1px solid var(--border); padding: 10px 4px; display: flex; gap: 10px; width: 100%; }
    .tech:hover, .tech.active { color: var(--accent); background: var(--accent-soft); }
    .tech { border-radius: 6px; padding: 10px 8px; }
    .tech .mono { color: var(--accent-2); min-width: 52px; }
  `
})
export class MitreExplorerPage implements OnInit {
  private api = inject(ApiService);
  /** Paramètre facultatif ?technique=T1566 (lien depuis une alerte). */
  readonly technique = input<string>();

  protected tactics = signal<MitreTactic[]>([]);
  protected selectedTactic = signal<MitreTactic | null>(null);
  protected techniques = signal<MitreTechnique[]>([]);
  protected details = signal<MitreTechniqueDetails | null>(null);
  protected query = '';
  protected listTitle = signal('');
  protected error = signal('');

  ngOnInit() {
    this.api.tactics().subscribe(t => {
      this.tactics.set(t);
      if (this.technique()) this.openTechnique(this.technique()!);
      else if (t.length) this.selectTactic(t[2] ?? t[0]);
    });
  }

  /** 1. Exploration des tactiques */
  selectTactic(t: MitreTactic) {
    this.selectedTactic.set(t);
    this.listTitle.set(`${t.nameFr} (${t.id})`);
    this.api.techniquesByTactic(t.id).subscribe(list => {
      this.techniques.set(list);
      if (list.length) this.openTechnique(list[0].id);
    });
  }

  /** 2. Exploration des techniques (recherche) */
  search() {
    const q = this.query.trim();
    if (!q) return;
    this.selectedTactic.set(null);
    this.listTitle.set(`Résultats pour « ${q} »`);
    this.api.searchTechniques(q).subscribe(list => {
      this.techniques.set(list);
      this.details.set(null);
      if (list.length) this.openTechnique(list[0].id);
    });
  }

  /** 3 & 4. Informations sur l'attaque et mesures de protection */
  openTechnique(id: string) {
    this.api.technique(id).subscribe({
      next: d => {
        this.details.set(d);
        this.error.set('');
        if (!this.techniques().some(t => t.id === d.technique.id)) {
          this.techniques.set([d.technique]);
          this.listTitle.set('Technique sélectionnée');
        }
      },
      error: e => this.error.set(errorMessage(e))
    });
  }
}
