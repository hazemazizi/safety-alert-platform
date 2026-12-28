import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { forkJoin, map, switchMap } from 'rxjs';
import { Api } from '../core/api';
import { explain } from '../core/errors';
import { Alert, NearbyAlert, Point, TUNIS } from '../core/models';
import { AlertTitle } from '../shared/alert-title';
import { KeyFacts } from '../shared/key-facts';
import { currentLocation } from '../shared/location';
import { AlertMap } from '../shared/map';
import { every10Seconds } from '../shared/refresh';
import { StatusTrack } from '../shared/status-track';

/** Open alerts first, then the ones someone is already working on, closest first in each group. */
@Component({
  selector: 'app-nearby',
  imports: [AlertMap, AlertTitle, KeyFacts, FormsModule, StatusTrack],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="split">
      <div class="panel">
        <h1>Nearby alerts</h1>
        <div class="search">
          <label>Within
            <select name="radius" [(ngModel)]="radiusKm">
              @for (km of [2, 5, 10, 25, 50]; track km) { <option [ngValue]="km">{{ km }} km</option> }
            </select>
          </label>
          <button type="button" class="secondary" (click)="locate()">Use my location</button>
        </div>
        <p class="hint">Click the map to search around another place. The list refreshes every 10 seconds.</p>
        @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        @if (nearby(); as nearby) {
          <p role="status"><strong>{{ openCount() }} open</strong>, {{ nearby.length - openCount() }} acknowledged</p>
          <ul class="rows">
            @for (item of nearby; track item.alert.id) {
              <li [id]="item.alert.id" [class.selected]="item.alert.id === selectedId()"
                (click)="selectedId.set(item.alert.id)">
                <div class="title">
                  <app-alert-title [alert]="item.alert" />
                  <span class="distance">{{ item.distanceKm.toFixed(1) }} km</span>
                </div>
                <app-key-facts [facts]="item.alert.keyFacts ?? []" />
                @if (item.alert.description) { <p>{{ item.alert.description }}</p> }
                <app-status-track [alert]="item.alert" />
                @if (item.alert.status === 'OPEN') {
                  <button type="button" [disabled]="busyId() === item.alert.id"
                    (click)="advance(item.alert)">Acknowledge</button>
                } @else {
                  <button type="button" class="secondary" [disabled]="busyId() === item.alert.id"
                    (click)="advance(item.alert)">Resolve</button>
                }
              </li>
            } @empty {
              <li class="empty">Nothing to do within {{ radiusKm() }} km. Widen the search to look further.</li>
            }
          </ul>
        } @else if (!error()) {
          <p class="loading" role="status">Loading alerts…</p>
        }
      </div>
      <app-map [center]="center()" [radiusKm]="radiusKm()" [alerts]="alerts()" [selectedId]="selectedId()"
        (clicked)="center.set($event)" (alertSelected)="show($event)" />
    </section>
  `,
})
export class Nearby {
  private readonly api = inject(Api);

  protected readonly center = signal<Point>(TUNIS);
  protected readonly radiusKm = signal(10);
  protected readonly nearby = signal<NearbyAlert[] | null>(null);
  protected readonly selectedId = signal<string | null>(null);
  protected readonly busyId = signal<string | null>(null);
  protected readonly error = signal('');

  protected readonly alerts = computed(() => (this.nearby() ?? []).map((item) => item.alert));
  protected readonly openCount = computed(() => this.alerts().filter((alert) => alert.status === 'OPEN').length);

  private readonly search = computed(() => ({ center: this.center(), radiusKm: this.radiusKm(), run: this.runs() }));
  private readonly runs = signal(0);

  constructor() {
    toObservable(this.search).pipe(
      switchMap(({ center, radiusKm }) => every10Seconds(() => forkJoin([
        this.api.nearby(center, radiusKm, 'OPEN'),
        this.api.nearby(center, radiusKm, 'ACKNOWLEDGED'),
      ]).pipe(map(([open, acknowledged]) => [...open, ...acknowledged])))),
      takeUntilDestroyed(),
    ).subscribe((result) => {
      if (result.ok) {
        this.nearby.set(result.value);
      }
      this.error.set(result.ok ? '' : explain(result.error));
    });
  }

  protected async locate() {
    try {
      this.center.set(await currentLocation());
    } catch (error) {
      this.error.set((error as Error).message);
    }
  }

  protected show(id: string) {
    this.selectedId.set(id);
    document.getElementById(id)?.scrollIntoView({ block: 'nearest' });
  }

  /** Moves the alert to its next status, then loads the list again. */
  protected advance(alert: Alert) {
    this.busyId.set(alert.id);
    const request = alert.status === 'OPEN' ? this.api.acknowledge(alert.id) : this.api.resolve(alert.id);
    request.subscribe({
      next: () => this.reload(),
      error: (error) => {
        this.reload();
        this.error.set(error.status === 409 ? 'Another responder was faster. The list is up to date again.'
          : explain(error));
      },
    });
  }

  private reload() {
    this.busyId.set(null);
    this.runs.update((run) => run + 1);
  }
}
