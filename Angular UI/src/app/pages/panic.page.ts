import { Component } from '@angular/core';

/** Shown instead of the whole app when the connection to the server is lost. */
@Component({
  selector: 'app-panic',
  template: `
    <section class="panic">
      <h1>Connection lost</h1>
      <p class="muted">All data was removed from this screen. Sign in again to continue.</p>
      <button class="btn" (click)="reload()">Sign in again</button>
    </section>
  `,
})
export class PanicPage {
  // A reload throws away everything held in memory.
  protected reload(): void {
    location.reload();
  }
}
