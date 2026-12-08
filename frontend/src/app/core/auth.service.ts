import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { AuthResponse, User } from './models';

const TOKEN_KEY = 'cg_token';
const USER_KEY = 'cg_user';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);

  readonly user = signal<User | null>(this.readUser());
  readonly isLoggedIn = computed(() => this.user() !== null && this.token !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  constructor() {
    this.applyTheme(this.user()?.theme ?? 'dark');
  }

  get token(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  }

  login(email: string, password: string) {
    return this.http.post<AuthResponse>('/api/auth/login', { email, password }).pipe(tap(r => this.store(r)));
  }

  register(fullName: string, email: string, password: string, company: string) {
    return this.http.post<AuthResponse>('/api/auth/register', { fullName, email, password, company })
      .pipe(tap(r => this.store(r)));
  }

  /** Met à jour l'utilisateur en mémoire après une modification du profil. */
  setUser(user: User) {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    this.user.set(user);
    this.applyTheme(user.theme);
  }

  logout() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.user.set(null);
    this.router.navigate(['/login']);
  }

  homeRoute(): string {
    return this.isAdmin() ? '/admin/dashboard' : '/dashboard';
  }

  private store(r: AuthResponse) {
    localStorage.setItem(TOKEN_KEY, r.token);
    this.setUser(r.user);
  }

  private readUser(): User | null {
    try {
      const raw = localStorage.getItem(USER_KEY);
      return raw && localStorage.getItem(TOKEN_KEY) ? JSON.parse(raw) as User : null;
    } catch {
      return null;
    }
  }

  private applyTheme(theme: string) {
    document.documentElement.classList.toggle('theme-light', theme === 'light');
  }
}
