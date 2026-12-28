import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { explain } from '../core/errors';
import { AlertType, Point, SEVERITIES, Severity, TUNIS, TYPES, label } from '../core/models';
import { currentLocation } from '../shared/location';
import { AlertMap } from '../shared/map';

@Component({
  selector: 'app-report',
  imports: [AlertMap, FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="split">
      <form class="panel" (ngSubmit)="submit()">
        <h1>Report an alert</h1>
        <fieldset>
          <legend>What is happening?</legend>
          <div class="choices">
            @for (option of types; track option) {
              <label class="choice">
                <input type="radio" name="type" [value]="option" [(ngModel)]="type" />
                <span>{{ label(option) }}</span>
              </label>
            }
          </div>
        </fieldset>
        <fieldset>
          <legend>How serious is it?</legend>
          <div class="choices">
            @for (option of severities; track option) {
              <label class="choice" [attr.data-severity]="option">
                <input type="radio" name="severity" [value]="option" [(ngModel)]="severity" />
                <span>{{ label(option) }}</span>
              </label>
            }
          </div>
        </fieldset>
        <label>What should responders know? (optional)
          <textarea name="description" [(ngModel)]="description" rows="3" maxlength="1000"></textarea>
        </label>
        <div class="where">
          <p>
            @if (place(); as place) {
              Location set: {{ place.lat.toFixed(5) }}, {{ place.lng.toFixed(5) }}
            } @else {
              Where is it? Use your location or click the map.
            }
          </p>
          <button type="button" class="secondary" (click)="locate()" [disabled]="locating()">
            {{ locating() ? 'Finding you…' : 'Use my location' }}
          </button>
        </div>
        @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        <button type="submit" class="urgent" [disabled]="busy() || !type() || !severity() || !place()">
          {{ busy() ? 'Sending…' : 'Report alert' }}
        </button>
      </form>
      <app-map [center]="center()" [picked]="place()" (clicked)="place.set($event)" />
    </section>
  `,
})
export class Report {
  private readonly api = inject(Api);
  private readonly router = inject(Router);

  protected readonly types = TYPES;
  protected readonly severities = SEVERITIES;
  protected readonly label = label;

  protected readonly type = signal<AlertType | null>(null);
  protected readonly severity = signal<Severity | null>(null);
  protected readonly description = signal('');
  protected readonly place = signal<Point | null>(null);
  protected readonly center = signal<Point>(TUNIS);
  protected readonly locating = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected async locate() {
    this.locating.set(true);
    this.error.set('');
    try {
      const here = await currentLocation();
      this.place.set(here);
      this.center.set(here);
    } catch (error) {
      this.error.set((error as Error).message);
    } finally {
      this.locating.set(false);
    }
  }

  protected submit() {
    this.busy.set(true);
    this.error.set('');
    this.api.report({
      type: this.type()!, severity: this.severity()!, description: this.description(), ...this.place()!,
    }).subscribe({
      next: () => this.router.navigate(['/my-alerts'], { queryParams: { reported: true } }),
      error: (error) => {
        this.busy.set(false);
        this.error.set(explain(error));
      },
    });
  }
}
