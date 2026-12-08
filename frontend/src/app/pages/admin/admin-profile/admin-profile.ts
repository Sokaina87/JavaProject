import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ApiService } from '../../../core/api.service';
import { AuthService } from '../../../core/auth.service';
import { ActivityLog } from '../../../core/models';
import { ProfileTabs } from '../../client/profile/profile-tabs';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/** Interface — Admin Profile (Membre 5) : profil, permissions et journal des actions d'administration. */
@Component({
  selector: 'cg-admin-profile',
  imports: [ProfileTabs, DatePipe, Icon, PageHeader],
  template: `
    <div class="page">
      <cg-page-header icon="terminal" path="admin/profile" command="id" title="Profil administrateur"
                      subtitle="Vos informations, la sécurité de votre compte et vos droits d'administration." />

      <div class="grid grid-2">
        <section class="card">
          <div class="card-header"><h2>Rôle et permissions</h2><span class="badge accent"><cg-icon name="key" [size]="12" />root</span></div>
          <ul class="clean small">
            @for (p of permissions; track p) { <li><cg-icon name="check-circle" [size]="16" class="accent" />{{ p }}</li> }
          </ul>
          @if (!auth.user()?.twoFactorEnabled) {
            <div class="alert-box error small"><cg-icon name="shield-alert" [size]="16" />La double authentification est fortement recommandée pour un compte administrateur.</div>
          }
        </section>
        <section class="card">
          <div class="card-header"><h2>Mes dernières actions d'administration</h2></div>
          <ul class="clean small">
            @for (e of myActions(); track e.id) {
              <li><span class="muted mono" style="min-width: 120px">{{ e.createdAt | date:'short' }}</span>{{ e.description }}</li>
            } @empty { <li class="empty">Aucune action récente</li> }
          </ul>
        </section>
      </div>

      <cg-profile-tabs />
    </div>`
})
export class AdminProfilePage implements OnInit {
  private api = inject(ApiService);
  protected auth = inject(AuthService);
  protected myActions = signal<ActivityLog[]>([]);
  protected readonly permissions = [
    'Superviser la plateforme et consulter les statistiques globales',
    'Créer, modifier, désactiver et supprimer des comptes utilisateurs',
    'Gérer les sources de données (NVD, PhishTank, MITRE ATT&CK) et lancer les synchronisations',
    'Gérer les alertes de veille globales',
    'Accéder à l\'ensemble des fonctionnalités d\'analyse'
  ];

  ngOnInit() {
    const email = this.auth.user()?.email;
    this.api.adminDashboard().subscribe(d =>
      this.myActions.set(d.adminEvents.filter(e => e.userEmail === email).slice(0, 8)));
  }
}
