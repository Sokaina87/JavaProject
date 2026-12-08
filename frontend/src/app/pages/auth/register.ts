import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { Icon } from '../../shared/icon';
import { AuthHero } from './auth-hero';

@Component({
  selector: 'cg-register',
  imports: [FormsModule, RouterLink, Icon, AuthHero],
  styleUrl: './auth.scss',
  template: `
    <div class="auth-page">
      <cg-auth-hero />
      <section class="form-side">
        <form class="card auth-card" (ngSubmit)="submit()">
          <div class="head">
            <span class="tag">// nouvel opérateur</span>
            <h2>Créer un compte</h2>
          </div>
          @if (error()) { <div class="alert-box error"><cg-icon name="alert-triangle" [size]="16" />{{ error() }}</div> }
          <label class="field">Nom complet
            <span class="input-icon"><cg-icon name="user" [size]="16" /><input name="fullName" [(ngModel)]="fullName" required maxlength="100"></span>
          </label>
          <label class="field">Email
            <span class="input-icon"><cg-icon name="mail" [size]="16" /><input type="email" name="email" [(ngModel)]="email" required autocomplete="username"></span>
          </label>
          <label class="field">Entreprise (facultatif)
            <span class="input-icon"><cg-icon name="server" [size]="16" /><input name="company" [(ngModel)]="company"></span>
          </label>
          <label class="field">Mot de passe
            <span class="input-icon"><cg-icon name="lock" [size]="16" /><input type="password" name="password" [(ngModel)]="password" required autocomplete="new-password"></span>
            <small class="muted">8 caractères minimum, avec majuscule, minuscule et chiffre.</small>
          </label>
          <label class="field">Confirmation du mot de passe
            <span class="input-icon"><cg-icon name="lock" [size]="16" /><input type="password" name="confirm" [(ngModel)]="confirm" required autocomplete="new-password"></span>
          </label>
          <button class="btn block" type="submit" [disabled]="loading()">
            @if (loading()) { <span class="spinner"></span> Création… } @else { <cg-icon name="user-plus" [size]="16" /> Créer mon compte }
          </button>
          <p class="small muted">Déjà inscrit ? <a routerLink="/login">Se connecter</a></p>
        </form>
      </section>
    </div>`
})
export class RegisterPage {
  private auth = inject(AuthService);
  private router = inject(Router);
  protected fullName = '';
  protected email = '';
  protected company = '';
  protected password = '';
  protected confirm = '';
  protected loading = signal(false);
  protected error = signal('');

  submit() {
    if (!this.fullName.trim() || !this.email.trim()) return this.error.set('Nom et email sont obligatoires.');
    if (!/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/.test(this.password)) {
      return this.error.set('Le mot de passe doit contenir au moins 8 caractères, dont une majuscule, une minuscule et un chiffre.');
    }
    if (this.password !== this.confirm) return this.error.set('Les mots de passe ne correspondent pas.');
    this.loading.set(true);
    this.error.set('');
    this.auth.register(this.fullName, this.email, this.password, this.company).subscribe({
      next: () => this.router.navigateByUrl('/dashboard'),
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }
}
