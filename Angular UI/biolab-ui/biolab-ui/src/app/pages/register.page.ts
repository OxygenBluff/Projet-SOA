import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SessionService } from '../core/session.service';
import { apiMessage } from '../core/util';

@Component({
  selector: 'app-register',
  imports: [RouterLink],
  template: `
    <section class="auth">
      <h1>Register</h1>
      <p class="muted">New accounts start at clearance level 1.</p>

      <div class="field">
        <label for="email">Email</label>
        <input id="email" type="email" autocomplete="username"
               [value]="email()" (input)="email.set($any($event.target).value)" />
      </div>
      <div class="field">
        <label for="password">Password</label>
        <input id="password" type="password" autocomplete="new-password"
               [value]="password()" (input)="password.set($any($event.target).value)"
               (keydown.enter)="submit()" />
      </div>

      @if (error()) { <p class="error">{{ error() }}</p> }
      @if (done()) { <p>Account created. <a routerLink="/login">Sign in</a></p> }

      <button class="btn" [disabled]="busy() || !email() || !password()" (click)="submit()">Create account</button>
      <p class="muted">Already registered? <a routerLink="/login">Sign in</a></p>
    </section>
  `,
})
export class RegisterPage {
  private session = inject(SessionService);

  protected email = signal('');
  protected password = signal('');
  protected busy = signal(false);
  protected done = signal(false);
  protected error = signal<string | null>(null);

  protected async submit(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    this.done.set(false);
    try {
      await this.session.register(this.email().trim(), this.password());
      this.done.set(true);
      this.email.set('');
    } catch (e) {
      this.error.set(apiMessage(e, 'Registration failed.'));
    } finally {
      this.password.set('');
      this.busy.set(false);
    }
  }
}
