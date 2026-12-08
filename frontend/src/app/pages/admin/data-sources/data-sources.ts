import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../../../core/api.service';
import { DataSource } from '../../../core/models';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

type SourceForm = {
  name: string; type: DataSource['type']; url: string; apiKey: string;
  description: string; enabled: boolean; syncIntervalHours: number;
};

/** Interface — Data Sources (Membre 6) : configuration et synchronisation de NVD, PhishTank, MITRE ATT&CK… */
@Component({
  selector: 'cg-data-sources',
  imports: [FormsModule, DatePipe, Icon, PageHeader],
  templateUrl: './data-sources.html',
  styles: `
    .source { position: relative; border: 1px solid var(--border); border-radius: 10px; padding: 18px; display: flex; flex-direction: column; gap: 12px; background: var(--surface-1); transition: border-color .15s, box-shadow .15s; }
    .source:hover { border-color: var(--accent-border); box-shadow: var(--glow-sm); }
    .type { width: 44px; height: 44px; border-radius: 10px; display: grid; place-items: center; color: var(--accent); background: var(--accent-soft); border: 1px solid var(--accent-border); }
  `
})
export class DataSourcesPage implements OnInit {
  private api = inject(ApiService);

  protected sources = signal<DataSource[]>([]);
  protected syncing = signal<number | null>(null);
  protected error = signal('');
  protected message = signal('');
  protected showForm = signal(false);
  protected editing = signal<DataSource | null>(null);
  protected form: SourceForm = this.emptyForm();

  protected readonly typeInfo: Record<string, { icon: string; label: string; hint: string }> = {
    NVD: { icon: 'bug', label: 'NVD (CVE)', hint: 'API REST CVE 2.0 du NIST. Importe les CVE publiées ces 7 derniers jours.' },
    PHISHTANK: { icon: 'fish', label: 'PhishTank', hint: 'Flux JSON PhishTank. Placez {apiKey} dans l\'URL pour y insérer votre clé.' },
    MITRE: { icon: 'target', label: 'MITRE ATT&CK', hint: 'Bundle STIX 2.1 enterprise-attack (fichier volumineux, ~40 Mo).' },
    CUSTOM: { icon: 'file', label: 'Flux personnalisé', hint: 'Fichier texte (une URL ou un domaine par ligne) ou JSON [{ "url": … }].' }
  };

  protected readonly statusInfo: Record<string, string> = {
    ACTIVE: 'Active', ERROR: 'Erreur', DISABLED: 'Désactivée', NEVER_SYNCED: 'Jamais synchronisée', SYNCING: 'Synchronisation…'
  };

  protected readonly statusIcon: Record<string, string> = {
    ACTIVE: 'check-circle', ERROR: 'x-circle', DISABLED: 'pause', NEVER_SYNCED: 'circle', SYNCING: 'refresh'
  };

  ngOnInit() {
    this.load();
  }

  load() {
    this.api.dataSources().subscribe({
      next: s => this.sources.set(s),
      error: e => this.error.set(errorMessage(e))
    });
  }

  sync(s: DataSource) {
    this.syncing.set(s.id);
    this.error.set('');
    this.api.syncDataSource(s.id).subscribe({
      next: r => {
        this.syncing.set(null);
        if (r.status === 'ERROR') this.error.set(r.lastMessage ?? 'Erreur de synchronisation');
        else this.flash(r.lastMessage ?? 'Synchronisation terminée');
        this.load();
      },
      error: e => { this.syncing.set(null); this.error.set(errorMessage(e)); }
    });
  }

  toggle(s: DataSource) {
    this.api.updateDataSource(s.id, { ...this.toBody(s), enabled: !s.enabled }).subscribe({
      next: () => this.load(),
      error: e => this.error.set(errorMessage(e))
    });
  }

  openCreate() {
    this.editing.set(null);
    this.form = this.emptyForm();
    this.showForm.set(true);
  }

  openEdit(s: DataSource) {
    this.editing.set(s);
    this.form = { ...this.toBody(s), apiKey: '' };
    this.showForm.set(true);
  }

  save() {
    const editing = this.editing();
    const obs = editing ? this.api.updateDataSource(editing.id, this.form) : this.api.createDataSource(this.form);
    obs.subscribe({
      next: () => { this.showForm.set(false); this.flash('Source enregistrée.'); this.load(); },
      error: e => this.error.set(errorMessage(e))
    });
  }

  remove(s: DataSource) {
    if (!confirm(`Supprimer la source « ${s.name} » ? Les données déjà importées sont conservées.`)) return;
    this.api.deleteDataSource(s.id).subscribe({
      next: () => { this.flash('Source supprimée.'); this.load(); },
      error: e => this.error.set(errorMessage(e))
    });
  }

  private toBody(s: DataSource): SourceForm {
    return {
      name: s.name, type: s.type, url: s.url ?? '', apiKey: '', description: s.description ?? '',
      enabled: s.enabled, syncIntervalHours: s.syncIntervalHours
    };
  }

  private emptyForm(): SourceForm {
    return { name: '', type: 'CUSTOM', url: '', apiKey: '', description: '', enabled: true, syncIntervalHours: 24 };
  }

  private flash(msg: string) {
    this.message.set(msg);
    setTimeout(() => this.message.set(''), 5000);
  }
}
