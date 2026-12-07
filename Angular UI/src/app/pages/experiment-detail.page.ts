import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClockService } from '../core/clock.service';
import { LabService } from '../core/lab.service';
import { Experiment, LabResult, Observation, Permission, Ticket } from '../core/models';
import { SessionService } from '../core/session.service';
import { TicketService } from '../core/ticket.service';
import { apiMessage, download, fmtDate, fmtRemaining, reasonText, short } from '../core/util';

/**
 * Two states, decided by whether a valid ticket exists for this experiment:
 *  - no ticket: a form to request one
 *  - ticket:    the data, a countdown, and a watermark. When the ticket ends, the data is removed.
 */
@Component({
  selector: 'app-experiment-detail',
  imports: [RouterLink],
  template: `
    <p><a routerLink="/experiments">Back to experiments</a></p>

    @if (error()) { <p class="error">{{ error() }}</p> }

    @if (ticket(); as t) {
      <div class="watermark" aria-hidden="true">
        @for (n of marks; track n) { <span>{{ mark() }}</span> }
      </div>

      <div class="head">
        <h1>{{ experiment()?.title ?? 'Experiment' }}</h1>
        <span class="countdown">Access ends in {{ remaining() }}</span>
      </div>
      <p>
        @for (p of t.permissions; track p) { <span class="pill">{{ p }}</span> }
        <span class="muted mono">ticket {{ short(t.id) }}</span>
      </p>

      @if (experiment(); as e) {
        <div class="panel">
          <dl class="facts">
            <dt>Status</dt><dd>{{ e.status }}</dd>
            <dt>Created by</dt><dd>{{ e.createdBy }}</dd>
            <dt>Created</dt><dd>{{ fmtDate(e.createdAt) }}</dd>
            <dt>Description</dt><dd>{{ e.description }}</dd>
          </dl>
        </div>

        <h2>Results</h2>
        @if (results().length === 0) {
          <p class="muted">No results recorded.</p>
        } @else {
          <div class="panel flush">
            <table>
              <thead><tr><th>Value</th><th>Unit</th><th>Recorded</th></tr></thead>
              <tbody>
                @for (r of results(); track r.id) {
                  <tr><td>{{ r.value }}</td><td>{{ r.unit }}</td><td class="muted">{{ fmtDate(r.recordedAt) }}</td></tr>
                }
              </tbody>
            </table>
          </div>
        }

        <h2>Observations</h2>
        @if (observations().length === 0) {
          <p class="muted">No observations recorded.</p>
        } @else {
          <div class="panel flush">
            <table>
              <thead><tr><th>Observation</th><th>Author</th><th>Recorded</th></tr></thead>
              <tbody>
                @for (o of observations(); track o.id) {
                  <tr><td>{{ o.text }}</td><td class="muted">{{ o.author }}</td><td class="muted">{{ fmtDate(o.createdAt) }}</td></tr>
                }
              </tbody>
            </table>
          </div>
        }

        @if (canWrite()) {
          <h2>Add data</h2>
          <div class="panel">
            <div class="row">
              <div class="field">
                <label for="rv">Result value</label>
                <input id="rv" type="text" [value]="resultValue()" (input)="resultValue.set($any($event.target).value)" />
              </div>
              <div class="field">
                <label for="ru">Unit</label>
                <input id="ru" type="text" [value]="resultUnit()" (input)="resultUnit.set($any($event.target).value)" />
              </div>
              <button class="btn quiet" [disabled]="busy() || !resultValue().trim()" (click)="addResult()">Add result</button>
            </div>
          </div>
          <div class="panel">
            <div class="row">
              <div class="field">
                <label for="ot">Observation</label>
                <input id="ot" type="text" [value]="observationText()" (input)="observationText.set($any($event.target).value)" />
              </div>
              <button class="btn quiet" [disabled]="busy() || !observationText().trim()" (click)="addObservation()">Add observation</button>
            </div>
          </div>
        }

        @if (canExport()) {
          <button class="btn quiet" [disabled]="busy()" (click)="exportData()">Export data</button>
        }
      } @else {
        <p class="muted">Loading</p>
      }
    } @else {
      <div class="head"><h1>Request access</h1></div>
      <p class="muted">Experiment <span class="mono">{{ short(id()) }}</span>. Access is limited in time and in permissions.</p>

      <div class="panel">
        <div class="check">
          <input id="p-read" type="checkbox" checked disabled />
          <label for="p-read">Read <span class="muted">(always included)</span></label>
        </div>
        <div class="check">
          <input id="p-write" type="checkbox" [checked]="wantWrite()" (change)="wantWrite.set($any($event.target).checked)" />
          <label for="p-write">Write <span class="muted">(clearance 2 or higher)</span></label>
        </div>
        <div class="check">
          <input id="p-export" type="checkbox" [checked]="wantExport()" (change)="wantExport.set($any($event.target).checked)" />
          <label for="p-export">Export <span class="muted">(clearance 3)</span></label>
        </div>

        <div class="field">
          <label for="minutes">Duration in minutes</label>
          <input id="minutes" type="number" min="1" max="60" [value]="minutes()" (input)="minutes.set(+$any($event.target).value)" />
        </div>
        <p class="muted">Your clearance is level {{ clearance() }}. A longer request is shortened to your maximum.</p>

        <button class="btn" [disabled]="busy()" (click)="request()">Request ticket</button>
      </div>
    }
  `,
})
export class ExperimentDetailPage {
  /** The :id of the route, bound by withComponentInputBinding(). */
  readonly id = input.required<string>();

  private lab = inject(LabService);
  private tickets = inject(TicketService);
  private session = inject(SessionService);
  private clock = inject(ClockService);

  protected readonly short = short;
  protected readonly fmtDate = fmtDate;
  protected readonly marks = Array.from({ length: 60 }, (_, i) => i);

  protected readonly experiment = signal<Experiment | null>(null);
  protected readonly results = signal<LabResult[]>([]);
  protected readonly observations = signal<Observation[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  // request form
  protected readonly wantWrite = signal(false);
  protected readonly wantExport = signal(false);
  protected readonly minutes = signal(10);

  // add-data forms
  protected readonly resultValue = signal('');
  protected readonly resultUnit = signal('');
  protected readonly observationText = signal('');

  protected readonly clearance = computed(() => this.session.user()?.clearance ?? 0);

  /** The active ticket for THIS experiment, if any. It turns undefined the moment the ticket expires. */
  protected readonly ticket = computed(() =>
    this.tickets.active().find((t) => t.resourceId.toLowerCase() === this.id().toLowerCase()));

  protected readonly canWrite = computed(() => this.ticket()?.permissions.includes('WRITE') ?? false);
  protected readonly canExport = computed(() => this.ticket()?.permissions.includes('EXPORT') ?? false);

  protected readonly remaining = computed(() => {
    const t = this.ticket();
    return t ? fmtRemaining(t.expiresAt - this.clock.now()) : '';
  });

  /** Printed faintly over the data: who is looking, and with which ticket. */
  protected readonly mark = computed(() =>
    `${short(this.session.user()?.id)}   ${short(this.ticket()?.id)}`);

  constructor() {
    // A ticket appears: load the data. The ticket disappears (expired, revoked, dropped): remove the data.
    effect(() => {
      const t = this.ticket();
      untracked(() => {
        if (t) {
          void this.loadAll(t);
        } else {
          this.clearData();
        }
      });
    });
  }

  protected async request(): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      const result = await this.tickets.issue(this.id(), this.permissions(), this.minutes());
      if (!result.granted) {
        this.error.set(reasonText(result.reason));
      }
    } catch (e) {
      this.error.set(apiMessage(e, 'The ticketing service did not answer.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async addResult(): Promise<void> {
    const t = this.ticket();
    if (!t) return;
    await this.guarded(t, async () => {
      await this.lab.addResult(this.id(), t.id, { value: this.resultValue().trim(), unit: this.resultUnit().trim() });
      this.resultValue.set('');
      this.resultUnit.set('');
      this.results.set(await this.lab.results(this.id(), t.id));
    });
  }

  protected async addObservation(): Promise<void> {
    const t = this.ticket();
    if (!t) return;
    await this.guarded(t, async () => {
      await this.lab.addObservation(this.id(), t.id, this.observationText().trim());
      this.observationText.set('');
      this.observations.set(await this.lab.observations(this.id(), t.id));
    });
  }

  protected async exportData(): Promise<void> {
    const t = this.ticket();
    if (!t) return;
    await this.guarded(t, async () => {
      download(await this.lab.exportData(this.id(), t.id), `export-${short(this.id())}`);
    });
  }

  private permissions(): Permission[] {
    const list: Permission[] = ['READ'];
    if (this.wantWrite()) list.push('WRITE');
    if (this.wantExport()) list.push('EXPORT');
    return list;
  }

  private async loadAll(t: Ticket): Promise<void> {
    await this.guarded(t, async () => {
      const id = this.id();
      const [experiment, results, observations] = await Promise.all([
        this.lab.experiment(id, t.id),
        this.lab.results(id, t.id),
        this.lab.observations(id, t.id),
      ]);
      this.experiment.set(experiment);
      this.results.set(results);
      this.observations.set(observations);
    });
  }

  /** Runs a call to Lab Data and turns a refusal into a message. A 401 means the ticket is dead: forget it. */
  private async guarded(t: Ticket, action: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
    } catch (e) {
      if (e instanceof HttpErrorResponse && e.status === 401) {
        this.tickets.drop(t.id);
      }
      this.error.set(apiMessage(e, 'The lab data service refused the request.'));
    } finally {
      this.busy.set(false);
    }
  }

  private clearData(): void {
    this.experiment.set(null);
    this.results.set([]);
    this.observations.set([]);
  }
}
