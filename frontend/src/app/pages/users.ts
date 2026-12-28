import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Api } from '../core/api';
import { Auth } from '../core/auth';
import { explain } from '../core/errors';
import { Page, ROLES, Role, User, label } from '../core/models';

@Component({
  selector: 'app-users',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>Users</h1>
      <p>A new role applies the next time the person signs in.</p>
      @if (saved()) { <p class="notice" role="status">{{ saved() }}</p> }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (page(); as page) {
        <ul class="rows">
          @for (user of page.items; track user.id) {
            <li class="line">
              <div><strong>{{ user.fullName }}</strong> <span class="hint">{{ user.email }}</span></div>
              @if (user.id === me()) {
                <span>{{ label(user.role) }} (you)</span>
              } @else {
                <select [ngModel]="user.role" (ngModelChange)="change(user, $event)"
                  [attr.aria-label]="'Role of ' + user.fullName">
                  @for (role of roles; track role) { <option [ngValue]="role">{{ label(role) }}</option> }
                </select>
              }
            </li>
          }
        </ul>
        @if (pages() > 1) {
          <nav class="pager" aria-label="Pages">
            <button type="button" class="secondary" [disabled]="page.page === 0" (click)="load(page.page - 1)">Previous</button>
            <span>Page {{ page.page + 1 }} of {{ pages() }}</span>
            <button type="button" class="secondary" [disabled]="page.page + 1 >= pages()" (click)="load(page.page + 1)">Next</button>
          </nav>
        }
      } @else if (!error()) {
        <p class="loading" role="status">Loading users…</p>
      }
    </section>
  `,
})
export class Users {
  private readonly api = inject(Api);

  protected readonly roles = ROLES;
  protected readonly label = label;
  protected readonly me = inject(Auth).userId;
  protected readonly page = signal<Page<User> | null>(null);
  protected readonly saved = signal('');
  protected readonly error = signal('');
  protected readonly pages = computed(() => Math.ceil((this.page()?.total ?? 0) / (this.page()?.size ?? 1)));

  constructor() {
    this.load(0);
  }

  protected load(page: number) {
    this.api.users(page).subscribe({
      next: (result) => this.page.set(result),
      error: (error) => this.error.set(explain(error)),
    });
  }

  protected change(user: User, role: Role) {
    this.saved.set('');
    this.error.set('');
    this.api.changeRole(user.id, role).subscribe({
      next: () => {
        this.saved.set(`${user.fullName}: role changed to ${label(role).toLowerCase()}.`);
        this.load(this.page()!.page);
      },
      error: (error) => {
        this.error.set(explain(error));
        this.load(this.page()!.page);
      },
    });
  }
}
