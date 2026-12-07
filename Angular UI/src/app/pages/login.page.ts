import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { SessionService } from '../core/session.service';
import { apiMessage } from '../core/util';

@Component({
  selector: 'app-login',
  imports: [RouterLink],
  template: `
    <section class="auth">
      <h1>Sign in</h1>
      <p class="muted">BioLab Maxima</p>

      <div class="field">
        <label for="email">Email</label>
        <input id="email" type="email" autocomplete="username"
               [value]="email()" (input)="email.set($any($event.target).value)" />
      </div>
      <div class="field">
        <label for="password">Password</label>
        <input id="password" type="password" autocomplete="current-password"
               [value]="password()" (input)="password.set($any($event.target).value)"
               (keydown.enter)="submit()" />
      </div>

      @if (error()) { <p class="error">{{ error() }}</p> }

      <button class="btn" [disabled]="busy() || !email() || !password()" (click)="submit()">Sign in</button>
      <p class="muted">No account? <a routerLink="/register">Register</a></p>
    </section>
  `,
})
export class LoginPage {
  private session = inject(SessionService);
  private router = inject(Router);

  protected email = signal('');
  protected password = signal('');
  protected busy = signal(false);
  protected error = signal<string | null>(null);

  protected async submit(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.session.login(this.email().trim(), this.password());
      await this.router.navigateByUrl('/experiments');
    } catch (e) {
      this.error.set(apiMessage(e, 'Sign in failed.'));
    } finally {
      this.password.set('');
      this.busy.set(false);
    }
  }
}
