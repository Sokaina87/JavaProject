import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../../../core/api.service';
import { EmailAnalysis } from '../../../core/models';
import { RiskBadge, ScoreGauge } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/**
 * Interface 3 — Email Analyzer (Membre 2) :
 * soumission des emails, analyse, résultats de détection, historique des analyses.
 */
@Component({
  selector: 'cg-email-analyzer',
  imports: [FormsModule, DatePipe, RiskBadge, ScoreGauge, Icon, PageHeader],
  templateUrl: './email-analyzer.html'
})
export class EmailAnalyzerPage implements OnInit {
  private api = inject(ApiService);

  protected sender = '';
  protected subject = '';
  protected body = '';
  protected loading = signal(false);
  protected error = signal('');
  protected result = signal<EmailAnalysis | null>(null);
  protected history = signal<EmailAnalysis[]>([]);

  ngOnInit() {
    this.loadHistory();
  }

  loadHistory() {
    this.api.emailHistory().subscribe(h => this.history.set(h));
  }

  loadExample() {
    this.sender = 'securite@amazon-remboursement-client.click';
    this.subject = 'ACTION REQUISE : remboursement en attente';
    this.body = 'Cher client,\n\nUn remboursement de 149,99 € est en attente sur votre compte Amazon. '
      + 'Pour le recevoir, vous devez confirmer vos informations bancaires dans les 48 heures, sinon votre compte sera suspendu !!!\n\n'
      + 'Confirmez ici : https://bit.ly/remb-amz\n\nPièce jointe : facture_remboursement.zip\n\nService client Amazon';
  }

  analyze() {
    if (!this.body.trim()) return this.error.set('Collez le contenu de l\'email à analyser.');
    this.loading.set(true);
    this.error.set('');
    this.api.analyzeEmail(this.sender, this.subject, this.body).subscribe({
      next: r => {
        this.result.set(r);
        this.loading.set(false);
        this.loadHistory();
      },
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }

  reset() {
    this.sender = this.subject = this.body = '';
    this.result.set(null);
  }

  show(a: EmailAnalysis) {
    this.result.set(a);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  remove(a: EmailAnalysis, ev: Event) {
    ev.stopPropagation();
    if (!confirm('Supprimer cette analyse de l\'historique ?')) return;
    this.api.deleteEmail(a.id).subscribe(() => {
      if (this.result()?.id === a.id) this.result.set(null);
      this.loadHistory();
    });
  }
}
