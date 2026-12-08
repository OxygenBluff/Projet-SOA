import { Injectable, signal } from '@angular/core';

/** One shared clock. Anything computed from now() updates every second. */
@Injectable({ providedIn: 'root' })
export class ClockService {
  readonly now = signal(Date.now());

  constructor() {
    setInterval(() => this.now.set(Date.now()), 1000);
  }
}
