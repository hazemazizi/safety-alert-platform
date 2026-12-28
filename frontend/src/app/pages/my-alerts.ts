import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Api } from '../core/api';
import { explain } from '../core/errors';
import { Alert } from '../core/models';
import { AlertTitle } from '../shared/alert-title';
import { KeyFacts } from '../shared/key-facts';
import { every10Seconds } from '../shared/refresh';
import { StatusTrack } from '../shared/status-track';

@Component({
  selector: 'app-my-alerts',
  imports: [AlertTitle, KeyFacts, RouterLink, StatusTrack],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>My alerts</h1>
      @if (justReported) {
        <p class="notice" role="status">Alert reported. This page shows when a responder takes it.</p>
      }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (alerts(); as alerts) {
        <ul class="rows">
          @for (alert of alerts; track alert.id) {
            <li>
              <div class="title"><app-alert-title [alert]="alert" /></div>
              <app-key-facts [facts]="alert.keyFacts ?? []" />
              @if (alert.description) { <p>{{ alert.description }}</p> }
              <app-status-track [alert]="alert" />
            </li>
          } @empty {
            <li class="empty">You have not reported anything. <a routerLink="/report">Report an alert</a></li>
          }
        </ul>
      } @else if (!error()) {
        <p class="loading" role="status">Loading your alerts…</p>
      }
    </section>
  `,
})
export class MyAlerts {
  private readonly api = inject(Api);

  protected readonly justReported = inject(ActivatedRoute).snapshot.queryParamMap.has('reported');
  protected readonly alerts = signal<Alert[] | null>(null);
  protected readonly error = signal('');

  constructor() {
    every10Seconds(() => this.api.myAlerts()).pipe(takeUntilDestroyed()).subscribe((result) => {
      if (result.ok) {
        this.alerts.set(result.value);
      }
      this.error.set(result.ok ? '' : explain(result.error));
    });
  }
}
