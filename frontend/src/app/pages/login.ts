import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Auth } from '../core/auth';
import { explain } from '../core/errors';

@Component({
  selector: 'app-login',
  imports: [FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="door">
      <div class="door-side">
        <p class="brand">SafetyAlert</p>
        <p>Report an emergency where you are. The responders closest to you see it on their map.</p>
        <ol class="track" aria-label="What happens to an alert">
          <li class="done"><strong>Reported</strong><span>You share where you are</span></li>
          <li class="done"><strong>Acknowledged</strong><span>A responder nearby takes it</span></li>
          <li><strong>Resolved</strong><span>Help has arrived</span></li>
        </ol>
      </div>
      <form (ngSubmit)="submit()">
        <h1>Sign in</h1>
        @if (expired) { <p class="notice">Your session has ended. Sign in again to continue.</p> }
        <label>Email
          <input type="email" name="email" [(ngModel)]="email" autocomplete="username" required />
        </label>
        <label>Password
          <input type="password" name="password" [(ngModel)]="password" autocomplete="current-password" required />
        </label>
        @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        <button type="submit" [disabled]="busy() || !email() || !password()">
          {{ busy() ? 'Signing in…' : 'Sign in' }}
        </button>
        <p>No account yet? <a routerLink="/register">Create one</a></p>
      </form>
    </section>
  `,
})
export class Login {
  private readonly auth = inject(Auth);
  private readonly router = inject(Router);

  protected readonly expired = inject(ActivatedRoute).snapshot.queryParamMap.has('expired');
  protected readonly email = signal('');
  protected readonly password = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected submit() {
    this.busy.set(true);
    this.error.set('');
    this.auth.login(this.email(), this.password()).subscribe({
      next: () => this.router.navigateByUrl(this.auth.home()),
      error: (error: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(error.status === 401 ? 'Email or password is wrong.' : explain(error));
      },
    });
  }
}
