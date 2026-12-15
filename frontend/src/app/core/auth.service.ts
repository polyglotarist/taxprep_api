import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { ClientType, Role } from './models';

export interface CurrentUser {
  email: string;
  roles: Role[];
  /** Seconds since the epoch. */
  expiresAt: number;
}

export interface SignUpAccount {
  clientType: ClientType;
  firstName: string;
  lastName: string;
  businessName: string | null;
  email: string;
  phone: string | null;
  password: string;
}

interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

const STORAGE_KEY = 'taxprep.token';

/**
 * Holds the JWT for this browser tab. sessionStorage (not localStorage) so closing the tab signs out,
 * which suits shared front-desk computers.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly token = signal<string | null>(AuthService.restore());

  readonly user = computed<CurrentUser | null>(() => {
    const token = this.token();
    return token ? decode(token) : null;
  });
  readonly isLoggedIn = computed(() => {
    const user = this.user();
    return !!user && user.expiresAt * 1000 > Date.now();
  });

  accessToken(): string | null {
    return this.isLoggedIn() ? this.token() : null;
  }

  hasAnyRole(...roles: Role[]): boolean {
    const user = this.user();
    return !!user && user.roles.some((r) => roles.includes(r));
  }

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/v1/auth/login', { email, password }).pipe(
      tap((res) => this.store(res)),
    );
  }

  /** Creates a client account and signs in with it. */
  signUp(account: SignUpAccount): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/v1/auth/sign-up', account).pipe(tap((res) => this.store(res)));
  }

  private store(res: LoginResponse): void {
    sessionStorage.setItem(STORAGE_KEY, res.accessToken);
    this.token.set(res.accessToken);
  }

  logout(redirect = true): void {
    sessionStorage.removeItem(STORAGE_KEY);
    this.token.set(null);
    if (redirect) {
      this.router.navigate(['/login']);
    }
  }

  private static restore(): string | null {
    const token = sessionStorage.getItem(STORAGE_KEY);
    const user = token ? decode(token) : null;
    return user && user.expiresAt * 1000 > Date.now() ? token : null;
  }
}

/** Reads the JWT payload (no signature check: the server does that on every call). */
export function decode(token: string): CurrentUser | null {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const claims = JSON.parse(atob(payload));
    return { email: claims.sub, roles: claims.roles ?? [], expiresAt: claims.exp };
  } catch {
    return null;
  }
}
