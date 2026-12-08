import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom, timeout } from 'rxjs';
import { CONFIG } from './config';
import { SessionService } from './session.service';
import { TicketService } from './ticket.service';

/**
 * The client half of the panic state.
 * While signed in, ping the Session Guarding Service every 2 seconds.
 * After 3 missed pings (or a 401 from the server), wipe everything and show the connection error.
 */
@Injectable({ providedIn: 'root' })
export class HeartbeatService {
  private http = inject(HttpClient);
  private session = inject(SessionService);
  private tickets = inject(TicketService);
  private timer: ReturnType<typeof setInterval> | undefined;
  private misses = 0;

  readonly healthy = signal(true);

  start(): void {
    if (!CONFIG.heartbeat.enabled || this.timer) return;
    this.misses = 0;
    this.timer = setInterval(() => void this.ping(), CONFIG.heartbeat.intervalMs);
  }

  stop(): void {
    clearInterval(this.timer);
    this.timer = undefined;
    this.misses = 0;
    this.healthy.set(true);
  }

  /** Also used by the "Simulate panic" button. */
  panic(): void {
    this.stop();
    this.tickets.wipe();
    this.session.wipe();
    this.session.panic.set(true);
  }

  private async ping(): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post(`${CONFIG.apiBase}/session/heartbeat`, null)
          .pipe(timeout(CONFIG.heartbeat.timeoutMs)));
      this.misses = 0;
      this.healthy.set(true);
    } catch (e) {
      if (e instanceof HttpErrorResponse && (e.status === 401 || e.status === 403)) {
        this.panic();   // the server declared this session dead
        return;
      }
      this.misses++;
      this.healthy.set(false);
      if (this.misses >= CONFIG.heartbeat.maxMisses) this.panic();
    }
  }
}
