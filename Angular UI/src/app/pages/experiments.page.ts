import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ExperimentSummary } from '../core/models';
import { LabService } from '../core/lab.service';
import { SessionService } from '../core/session.service';
import { apiMessage, short } from '../core/util';

/** The discovery list: needs only the access token, shows id and title, never the data itself. */
@Component({
  selector: 'app-experiments',
  imports: [RouterLink],
  template: `
    <div class="head">
      <h1>Experiments</h1>
      @if (canCreate()) {
        <button class="btn quiet" (click)="creating.set(!creating())">
          {{ creating() ? 'Cancel' : 'New experiment' }}
        </button>
      }
    </div>
    <p class="muted">Opening an experiment requires a ticket.</p>

    @if (error()) { <p class="error">{{ error() }}</p> }

    @if (creating()) {
      <div class="panel">
        <div class="field">
          <label for="title">Title</label>
          <input id="title" type="text" [value]="title()" (input)="title.set($any($event.target).value)" />
        </div>
        <div class="field">
          <label for="description">Description</label>
          <textarea id="description" [value]="description()" (input)="description.set($any($event.target).value)"></textarea>
        </div>
        <button class="btn" [disabled]="busy() || !title().trim()" (click)="create()">Create</button>
      </div>
    }

    @if (loading()) {
      <p class="muted">Loading</p>
    } @else if (items().length === 0) {
      <p class="muted">No experiments.</p>
    } @else {
      <div class="panel flush">
        <table>
          <thead><tr><th>Title</th><th>Id</th><th></th></tr></thead>
          <tbody>
            @for (e of items(); track e.id) {
              <tr>
                <td>{{ e.title }}</td>
                <td class="mono muted">{{ short(e.id) }}</td>
                <td class="right"><a [routerLink]="['/experiments', e.id]">Open</a></td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class ExperimentsPage {
  private lab = inject(LabService);
  private session = inject(SessionService);

  protected readonly short = short;

  protected items = signal<ExperimentSummary[]>([]);
  protected loading = signal(true);
  protected busy = signal(false);
  protected error = signal<string | null>(null);
  protected creating = signal(false);
  protected title = signal('');
  protected description = signal('');

  // creating needs clearance 2 or more: Lab Data checks it too, this only hides the button
  protected canCreate = computed(() => (this.session.user()?.clearance ?? 0) >= 2);

  constructor() {
    void this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.error.set(null);
    try {
      this.items.set(await this.lab.listExperiments());
    } catch (e) {
      this.error.set(apiMessage(e, 'Could not load the experiments.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected async create(): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.lab.createExperiment(this.title().trim(), this.description().trim());
      this.title.set('');
      this.description.set('');
      this.creating.set(false);
      await this.load();
    } catch (e) {
      this.error.set(apiMessage(e, 'Could not create the experiment.'));
    } finally {
      this.busy.set(false);
    }
  }
}
