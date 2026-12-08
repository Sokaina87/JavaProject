import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../../../core/api.service';
import { AuthService } from '../../../core/auth.service';
import { User } from '../../../core/models';
import { Icon } from '../../../shared/icon';
import { PageHeader } from '../../../shared/cyber';

/** Interface — Users Management (Membre 6) : liste, recherche, création, rôles, activation, suppression. */
@Component({
  selector: 'cg-users-management',
  imports: [FormsModule, DatePipe, Icon, PageHeader],
  templateUrl: './users-management.html'
})
export class UsersManagementPage implements OnInit {
  private api = inject(ApiService);
  protected auth = inject(AuthService);

  protected users = signal<User[]>([]);
  protected filters = { q: '', role: '', enabled: '' };
  protected error = signal('');
  protected message = signal('');
  protected showForm = signal(false);
  protected editing = signal<User | null>(null);
  protected form = { fullName: '', email: '', password: '', role: 'CLIENT', company: '' };

  ngOnInit() {
    this.load();
  }

  load() {
    this.api.adminUsers(this.filters.q, this.filters.role, this.filters.enabled).subscribe({
      next: u => this.users.set(u),
      error: e => this.error.set(errorMessage(e))
    });
  }

  openCreate() {
    this.editing.set(null);
    this.form = { fullName: '', email: '', password: '', role: 'CLIENT', company: '' };
    this.showForm.set(true);
  }

  openEdit(u: User) {
    this.editing.set(u);
    this.form = { fullName: u.fullName, email: u.email, password: '', role: u.role, company: u.company ?? '' };
    this.showForm.set(true);
  }

  save() {
    this.error.set('');
    const editing = this.editing();
    const obs = editing
      ? this.api.updateUser(editing.id, { fullName: this.form.fullName, role: this.form.role, company: this.form.company })
      : this.api.createUser(this.form);
    obs.subscribe({
      next: () => {
        this.showForm.set(false);
        this.flash(editing ? 'Utilisateur modifié.' : 'Utilisateur créé.');
        this.load();
      },
      error: e => this.error.set(errorMessage(e))
    });
  }

  toggleEnabled(u: User) {
    this.api.updateUser(u.id, { enabled: !u.enabled }).subscribe({
      next: () => { this.flash(u.enabled ? 'Compte désactivé.' : 'Compte réactivé.'); this.load(); },
      error: e => this.error.set(errorMessage(e))
    });
  }

  remove(u: User) {
    if (!confirm(`Supprimer définitivement le compte ${u.email} et toutes ses données ?`)) return;
    this.api.deleteUser(u.id).subscribe({
      next: () => { this.flash('Utilisateur supprimé.'); this.load(); },
      error: e => this.error.set(errorMessage(e))
    });
  }

  isSelf(u: User) {
    return u.id === this.auth.user()?.id;
  }

  private flash(msg: string) {
    this.message.set(msg);
    setTimeout(() => this.message.set(''), 3000);
  }
}
