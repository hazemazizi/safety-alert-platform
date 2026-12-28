import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { Auth } from '../core/auth';
import { explain } from '../core/errors';

@Component({
  selector: 'app-register',
  imports: [FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="door">
      <div class="door-side">
        <p class="brand">SafetyAlert</p>
        <p>With an account you can report emergencies, follow what happens to them, and keep the people to call
          in one place.</p>
        <ol class="track" aria-label="What happens to an alert">
          <li class="done"><strong>Reported</strong><span>You share where you are</span></li>
          <li class="done"><strong>Acknowledged</strong><span>A responder nearby takes it</span></li>
          <li><strong>Resolved</strong><span>Help has arrived</span></li>
        </ol>
      </div>
      <form #form="ngForm" (ngSubmit)="submit()">
        <h1>Create an account</h1>
        <label>Full name
          <input name="fullName" [(ngModel)]="fullName" autocomplete="name" maxlength="100" required />
        </label>
        <label>Email
          <input type="email" name="email" [(ngModel)]="email" autocomplete="username" required email />
        </label>
        <label>Phone (optional)
          <input type="tel" name="phone" [(ngModel)]="phone" autocomplete="tel" />
        </label>
        <label>Password
          <input type="password" name="password" [(ngModel)]="password" autocomplete="new-password"
            minlength="8" maxlength="72" required aria-describedby="password-rule" />
        </label>
        <p class="hint" id="password-rule">At least 8 characters.</p>
        @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        <button type="submit" [disabled]="busy() || form.invalid">
          {{ busy() ? 'Creating your account…' : 'Create account' }}
        </button>
        <p>Already registered? <a routerLink="/login">Sign in</a></p>
      </form>
    </section>
  `,
})
export class Register {
  private readonly auth = inject(Auth);
  private readonly router = inject(Router);

  protected readonly fullName = signal('');
  protected readonly email = signal('');
  protected readonly phone = signal('');
  protected readonly password = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected submit() {
    const [email, password] = [this.email(), this.password()];
    this.busy.set(true);
    this.error.set('');
    this.auth.register({ email, password, fullName: this.fullName(), phone: this.phone().trim() || null })
      .pipe(switchMap(() => this.auth.login(email, password)))
      .subscribe({
        next: () => this.router.navigateByUrl(this.auth.home()),
        error: (error) => {
          this.busy.set(false);
          this.error.set(explain(error));
        },
      });
  }
}
