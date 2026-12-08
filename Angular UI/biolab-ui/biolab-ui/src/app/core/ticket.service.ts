import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ClockService } from './clock.service';
import { CONFIG } from './config';
import { IssueResult, Permission, Ticket } from './models';
import { SessionService } from './session.service';
import { esc } from './util';

const NS = 'http://biolab.maxima/ticketing';

/** Talks SOAP to the Ticketing Service and keeps the granted tickets in memory only. */
@Injectable({ providedIn: 'root' })
export class TicketService {
  private http = inject(HttpClient);
  private session = inject(SessionService);
  private clock = inject(ClockService);
  private list = signal<Ticket[]>([]);

  /** Tickets that have not expired yet. Re-evaluated every second by the clock. */
  readonly active = computed(() => {
    const now = this.clock.now();
    return this.list().filter((t) => t.expiresAt > now);
  });

  async issue(resourceId: string, permissions: Permission[], minutes: number): Promise<IssueResult> {
    const perms = permissions.map((p) => `<t:permission>${p}</t:permission>`).join('');
    const body =
      `<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:t="${NS}">` +
      `<soapenv:Header/><soapenv:Body><t:issueTicketRequest>` +
      `<t:identityToken>${esc(this.session.token() ?? '')}</t:identityToken>` +
      `<t:resourceId>${esc(resourceId)}</t:resourceId>` +
      perms +
      `<t:durationMinutes>${Math.round(minutes)}</t:durationMinutes>` +
      `</t:issueTicketRequest></soapenv:Body></soapenv:Envelope>`;

    const xml = await firstValueFrom(
      this.http.post(`${CONFIG.apiBase}/ticketing`, body, {
        headers: { 'Content-Type': 'text/xml' },
        responseType: 'text',
      }));

    const doc = new DOMParser().parseFromString(xml, 'text/xml');
    const text = (name: string): string | undefined =>
      doc.getElementsByTagNameNS(NS, name)[0]?.textContent ?? undefined;

    const granted = text('granted');
    if (granted === undefined) {
      throw new Error('Unexpected answer from the ticketing service.');
    }
    if (granted !== 'true') {
      return { granted: false, reason: text('reason') };
    }

    const ticket: Ticket = {
      id: text('ticketId') ?? '',
      resourceId,
      permissions: Array.from(doc.getElementsByTagNameNS(NS, 'permission')).map((e) => e.textContent as Permission),
      expiresAt: Date.parse(text('expiresAt') ?? ''),
    };
    this.list.update((l) => [...l, ticket]);
    return { granted: true };
  }

  /** Forget one ticket, for example when the lab data service says it is no longer valid. */
  drop(ticketId: string): void {
    this.list.update((l) => l.filter((t) => t.id !== ticketId));
  }

  wipe(): void {
    this.list.set([]);
  }
}
