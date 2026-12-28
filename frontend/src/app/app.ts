import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Auth } from './core/auth';
import { Role } from './core/models';

const LINKS: Record<Role, { path: string; name: string }[]> = {
  CITIZEN: [
    { path: '/report', name: 'Report' },
    { path: '/my-alerts', name: 'My alerts' },
    { path: '/contacts', name: 'Contacts' },
  ],
  RESPONDER: [
    { path: '/nearby', name: 'Nearby alerts' },
    { path: '/dashboard', name: 'Dashboard' },
  ],
  ADMIN: [
    { path: '/dashboard', name: 'Dashboard' },
    { path: '/nearby', name: 'Nearby alerts' },
    { path: '/users', name: 'Users' },
  ],
};

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (links(); as links) {
      <header class="bar">
        <span class="brand">SafetyAlert</span>
        <nav aria-label="Main">
          @for (link of links; track link.path) {
            <a [routerLink]="link.path" routerLinkActive="active" ariaCurrentWhenActive="page">{{ link.name }}</a>
          }
        </nav>
        <button type="button" class="plain" (click)="signOut()">Sign out</button>
      </header>
    }
    <main><router-outlet /></main>
  `,
})
export class App {
  private readonly auth = inject(Auth);
  private readonly router = inject(Router);

  protected readonly links = computed(() => {
    const role = this.auth.role();
    return role && LINKS[role];
  });

  protected signOut() {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}
