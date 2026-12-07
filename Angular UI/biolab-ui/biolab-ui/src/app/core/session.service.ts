import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { CONFIG } from './config';
import { AuthResponse, UserInfo } from './models';

/** Reads the claims from a JWT payload. Display only: verification is the servers' job. */
function decode(token: string | null): UserInfo | null {
  if (!token) return null;
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const c = JSON.parse(atob(payload));
    return { id: c.sub, roles: c.roles ?? [], clearance: c.clearance ?? 0, sid: c.sid ?? '', exp: c.exp ?? 0 };
  } catch {
    return null;
  }
}

/**
 * Who is signed in. Tokens live in memory only (no localStorage),
 * so a reload or the panic state removes them completely.
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  private http = inject(HttpClient);
  private accessToken = signal<string | null>(null);
  private refreshToken = signal<string | null>(null);
  private refreshTimer: ReturnType<typeof setTimeout> | undefined;

  readonly panic = signal(false);
  readonly token = this.accessToken.asReadonly();
  readonly user = computed(() => decode(this.accessToken()));
  readonly loggedIn = computed(() => this.user() !== null);

  async login(email: string, password: string): Promise<void> {
    const res = await firstValueFrom(
      this.http.post<AuthResponse>(`${CONFIG.apiBase}/auth/login`, { email, password }));
    this.setTokens(res);
  }

  async register(email: string, password: string): Promise<void> {
    await firstValueFrom(this.http.post<void>(`${CONFIG.apiBase}/auth/register`, { email, password }));
  }

  async logout(): Promise<void> {
    const refresh = this.refreshToken();
    this.wipe();
    if (!refresh) return;
    try {
      await firstValueFrom(this.http.post<void>(`${CONFIG.apiBase}/auth/logout`, null,
        { headers: { Authorization: `Bearer ${refresh}` } }));
    } catch {
      // already expired or unreachable: nothing more to do
    }
  }

  /** Forgets everything. Used by logout and by the panic state. */
  wipe(): void {
    clearTimeout(this.refreshTimer);
    this.accessToken.set(null);
    this.refreshToken.set(null);
  }

  private setTokens(res: AuthResponse): void {
    this.accessToken.set(res.accessToken);
    this.refreshToken.set(res.refreshToken);
    this.scheduleRefresh();
  }

  private scheduleRefresh(): void {
    clearTimeout(this.refreshTimer);
    const user = this.user();
    if (!user) return;
    const delay = Math.max(user.exp * 1000 - Date.now() - CONFIG.refreshMarginMs, 5000);
    this.refreshTimer = setTimeout(() => void this.refresh(), delay);
  }

  /** The refresh token is single use: each call returns a new pair. */
  private async refresh(): Promise<void> {
    const refresh = this.refreshToken();
    if (!refresh) return;
    try {
      const res = await firstValueFrom(this.http.post<AuthResponse>(`${CONFIG.apiBase}/auth/refresh`, null,
        { headers: { Authorization: `Bearer ${refresh}` } }));
      this.setTokens(res);
    } catch {
      this.wipe();   // refresh refused: back to the sign in page
    }
  }
}
