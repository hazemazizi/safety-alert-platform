import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { tap } from 'rxjs';
import { Role } from './models';

interface Session {
  token: string;
  userId: string;
  role: Role;
  expiresAt: number;
}

const STORAGE_KEY = 'safetyalert.token';

/**
 * Keeps the token for this browser tab. The role inside it only decides what the app shows:
 * the services check the token again on every request.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly http = inject(HttpClient);
  private readonly session = signal(readSession(sessionStorage.getItem(STORAGE_KEY)));

  readonly role = computed(() => this.session()?.role ?? null);
  readonly userId = computed(() => this.session()?.userId ?? null);

  /** The token, or null when signed out or expired. */
  token(): string | null {
    const session = this.session();
    return session && session.expiresAt > Date.now() ? session.token : null;
  }

  login(email: string, password: string) {
    return this.http
      .post<{ accessToken: string }>('/api/auth/login', { email, password })
      .pipe(tap(({ accessToken }) => {
        sessionStorage.setItem(STORAGE_KEY, accessToken);
        this.session.set(readSession(accessToken));
      }));
  }

  register(user: { email: string; password: string; fullName: string; phone: string | null }) {
    return this.http.post<unknown>('/api/auth/register', user);
  }

  logout() {
    sessionStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
  }

  /** The first page for the signed-in role. */
  home(): string {
    switch (this.role()) {
      case 'CITIZEN': return '/report';
      case 'RESPONDER': return '/nearby';
      case 'ADMIN': return '/dashboard';
      default: return '/login';
    }
  }
}

function readSession(token: string | null): Session | null {
  if (!token) {
    return null;
  }
  try {
    const claims = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return { token, userId: claims.sub, role: claims.role, expiresAt: claims.exp * 1000 };
  } catch {
    return null;
  }
}
