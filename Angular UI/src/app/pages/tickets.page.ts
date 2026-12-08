import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClockService } from '../core/clock.service';
import { Ticket } from '../core/models';
import { TicketService } from '../core/ticket.service';
import { fmtRemaining, short } from '../core/util';

@Component({
  selector: 'app-tickets',
  imports: [RouterLink],
  template: `
    <div class="head"><h1>Tickets</h1></div>
    <p class="muted">Tickets are kept in memory only. They disappear when they expire or when you leave.</p>

    @if (tickets.active().length === 0) {
      <p class="muted">No active tickets.</p>
    } @else {
      <div class="panel flush">
        <table>
          <thead><tr><th>Experiment</th><th>Permissions</th><th>Time left</th><th></th></tr></thead>
          <tbody>
            @for (t of tickets.active(); track t.id) {
              <tr>
                <td class="mono">{{ short(t.resourceId) }}</td>
                <td>@for (p of t.permissions; track p) { <span class="pill">{{ p }}</span> }</td>
                <td class="countdown">{{ remaining(t) }}</td>
                <td class="right"><a [routerLink]="['/experiments', t.resourceId]">Open</a></td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class TicketsPage {
  protected readonly tickets = inject(TicketService);
  private readonly clock = inject(ClockService);

  protected readonly short = short;

  protected remaining(t: Ticket): string {
    return fmtRemaining(t.expiresAt - this.clock.now());
  }
}
