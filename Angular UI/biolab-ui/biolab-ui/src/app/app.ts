import { Component, computed, effect, inject, untracked } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { CONFIG } from './core/config';
import { HeartbeatService } from './core/heartbeat.service';
import { SessionService } from './core/session.service';
import { TicketService } from './core/ticket.service';
import { short } from './core/util';
import { PanicPage } from './pages/panic.page';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, PanicPage],
  template: `
    @if (session.panic()) {
      <app-panic />
    } @else {
      @if (session.loggedIn()) {
        <header class="topbar">
          <span class="brand">BioLab Maxima</span>
          <nav>
            <a routerLink="/experiments" routerLinkActive="active">Experiments</a>
            <a routerLink="/tickets" routerLinkActive="active">Tickets<span class="count">{{ tickets.active().length }}</span></a>
          </nav>
          <span class="spacer"></span>
          @if (showHeartbeat) {
            <span class="status" [class.bad]="!heartbeat.healthy()">
              {{ heartbeat.healthy() ? 'Connected' : 'Connection unstable' }}
            </span>
          }
          <span class="muted mono">{{ shortId() }} / level {{ session.user()?.clearance }}</span>
          @if (devTools) {
            <button class="link" (click)="heartbeat.panic()">Simulate panic</button>
          }
          <button class="link" (click)="logout()">Sign out</button>
        </header>
      }
      <main class="page">
        <router-outlet />
      </main>
    }
  `,
})
export class App {
  protected readonly session = inject(SessionService);
  protected readonly tickets = inject(TicketService);
  protected readonly heartbeat = inject(HeartbeatService);
  private readonly router = inject(Router);

  protected readonly showHeartbeat = CONFIG.heartbeat.enabled;
  protected readonly devTools = CONFIG.devTools;
  protected readonly shortId = computed(() => short(this.session.user()?.id));

  private wasLoggedIn = false;

  constructor() {
    // Reacts to signing in and out: heartbeat on/off, and back to the sign in page.
    effect(() => {
      const loggedIn = this.session.loggedIn();
      untracked(() => {
        if (loggedIn) {
          this.heartbeat.start();
        } else {
          this.heartbeat.stop();
          if (this.wasLoggedIn && !this.session.panic()) {
            void this.router.navigateByUrl('/login');
          }
        }
        this.wasLoggedIn = loggedIn;
      });
    });
  }

  protected async logout(): Promise<void> {
    await this.session.logout();
    this.tickets.wipe();
  }
}
