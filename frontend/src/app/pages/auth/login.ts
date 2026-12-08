import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { Icon } from '../../shared/icon';
import { AuthHero } from './auth-hero';

@Component({
  selector: 'cg-login',
  imports: [FormsModule, RouterLink, Icon, AuthHero],
  styleUrl: './auth.scss',
  template: `
    <div class="auth-page">
      <cg-auth-hero />
      <section class="form-side">
        <form class="card auth-card" (ngSubmit)="submit()">
          <div class="head">
            <span class="tag">// accès sécurisé</span>
            <h2>Connexion</h2>
            <p class="muted small">Identifiez-vous pour accéder à votre espace.</p>
          </div>
          @if (error()) { <div class="alert-box error"><cg-icon name="alert-triangle" [size]="16" />{{ error() }}</div> }
          <label class="field">Email
            <span class="input-icon"><cg-icon name="user" [size]="16" />
              <input type="email" name="email" [(ngModel)]="email" required autocomplete="username" placeholder="nom@entreprise.fr">
            </span>
          </label>
          <label class="field">Mot de passe
            <span class="input-icon"><cg-icon name="lock" [size]="16" />
              <input type="password" name="password" [(ngModel)]="password" required autocomplete="current-password" placeholder="••••••••">
            </span>
          </label>
          <button class="btn block" type="submit" [disabled]="loading()">
            @if (loading()) { <span class="spinner"></span> Authentification… } @else { <cg-icon name="key" [size]="16" /> Se connecter }
          </button>
          <p class="small muted">Pas encore de compte ? <a routerLink="/register">Créer un compte</a></p>
          <div class="demo">
            <span class="t">Comptes de démonstration</span>
            <button type="button" (click)="fill('client@cyberguard.ai', 'Client@1234')"><cg-icon name="user" [size]="14" />client&#64;cyberguard.ai <span>/ Client&#64;1234</span></button>
            <button type="button" (click)="fill('admin@cyberguard.ai', 'Admin@1234')"><cg-icon name="terminal" [size]="14" />admin&#64;cyberguard.ai <span>/ Admin&#64;1234</span></button>
          </div>
        </form>
      </section>
    </div>`
})
export class LoginPage {
  private auth = inject(AuthService);
  private router = inject(Router);
  protected email = '';
  protected password = '';
  protected loading = signal(false);
  protected error = signal('');

  fill(email: string, password: string) {
    this.email = email;
    this.password = password;
  }

  submit() {
    if (!this.email || !this.password) {
      this.error.set('Veuillez renseigner votre email et votre mot de passe.');
      return;
    }
    this.loading.set(true);
    this.error.set('');
    this.auth.login(this.email, this.password).subscribe({
      next: () => this.router.navigateByUrl(this.auth.homeRoute()),
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }
}
