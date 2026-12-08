import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../../../core/api.service';
import { AuthService } from '../../../core/auth.service';
import { SecurityOverview } from '../../../core/models';
import { ACTIVITY_ICONS, ACTIVITY_LABELS } from '../../../shared/labels';
import { LabelPipe, ScoreGauge } from '../../../shared/ui';
import { Icon } from '../../../shared/icon';

type Tab = 'info' | 'edit' | 'security' | 'prefs';

/**
 * Profil — 4 axes : informations personnelles, modification du profil, sécurité du compte, préférences.
 * Utilisé par l'espace Client et l'espace Administrateur.
 */
@Component({
  selector: 'cg-profile-tabs',
  imports: [FormsModule, DatePipe, LabelPipe, ScoreGauge, Icon],
  templateUrl: './profile-tabs.html'
})
export class ProfileTabs implements OnInit {
  private api = inject(ApiService);
  protected auth = inject(AuthService);
  protected readonly ACTIVITY_LABELS = ACTIVITY_LABELS;
  protected readonly ACTIVITY_ICONS = ACTIVITY_ICONS;

  protected tab = signal<Tab>('info');
  protected security = signal<SecurityOverview | null>(null);
  protected message = signal('');
  protected error = signal('');
  protected saving = signal(false);

  protected form = { fullName: '', phone: '', company: '', jobTitle: '' };
  protected pwd = { current: '', next: '', confirm: '' };
  protected prefs = { language: 'fr', theme: 'dark' as 'dark' | 'light', emailNotifications: true, alertNotifications: true };

  ngOnInit() {
    this.api.getProfile().subscribe(u => {
      this.auth.setUser(u);
      this.resetForm();
    });
    this.resetForm();
    this.loadSecurity();
  }

  select(t: Tab) {
    this.tab.set(t);
    this.message.set('');
    this.error.set('');
  }

  resetForm() {
    const u = this.auth.user();
    if (!u) return;
    this.form = { fullName: u.fullName, phone: u.phone ?? '', company: u.company ?? '', jobTitle: u.jobTitle ?? '' };
    this.prefs = { language: u.language, theme: u.theme, emailNotifications: u.emailNotifications, alertNotifications: u.alertNotifications };
  }

  loadSecurity() {
    this.api.getSecurity().subscribe(s => this.security.set(s));
  }

  saveProfile() {
    if (!this.form.fullName.trim()) return this.error.set('Le nom est obligatoire.');
    this.run(this.api.updateProfile(this.form), 'Profil mis à jour.', u => { this.auth.setUser(u); this.loadSecurity(); });
  }

  changePassword() {
    if (this.pwd.next !== this.pwd.confirm) return this.error.set('Les nouveaux mots de passe ne correspondent pas.');
    this.run(this.api.changePassword(this.pwd.current, this.pwd.next), 'Mot de passe modifié avec succès.', () => {
      this.pwd = { current: '', next: '', confirm: '' };
      this.loadSecurity();
    });
  }

  toggle2fa(enabled: boolean) {
    this.run(this.api.updateSecurity(enabled), enabled ? 'Authentification à deux facteurs activée.' : '2FA désactivée.',
      u => { this.auth.setUser(u); this.loadSecurity(); });
  }

  savePreferences() {
    this.run(this.api.updatePreferences(this.prefs), 'Préférences enregistrées.', u => this.auth.setUser(u));
  }

  private run<T>(obs: import('rxjs').Observable<T>, ok: string, then: (v: T) => void) {
    this.saving.set(true);
    this.message.set('');
    this.error.set('');
    obs.subscribe({
      next: v => { then(v); this.message.set(ok); this.saving.set(false); },
      error: e => { this.error.set(errorMessage(e)); this.saving.set(false); }
    });
  }
}
