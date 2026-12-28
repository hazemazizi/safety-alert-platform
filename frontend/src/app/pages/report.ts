import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { explain } from '../core/errors';
import { AlertType, NewAlert, Point, SEVERITIES, Severity, TUNIS, TYPES, Triage, label } from '../core/models';
import { KeyFacts } from '../shared/key-facts';
import { currentLocation } from '../shared/location';
import { AlertMap } from '../shared/map';

@Component({
  selector: 'app-report',
  imports: [AlertMap, FormsModule, KeyFacts],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="split">
      <form class="panel" (ngSubmit)="submit()">
        <h1>Report an alert</h1>
        <label>What is happening? Describe it in your own words (optional)
          <textarea name="description" [ngModel]="description()" (ngModelChange)="describe($event)" rows="3"
            maxlength="1000" aria-describedby="triage-note"></textarea>
        </label>
        <p class="hint" id="triage-note">We check your description automatically to suggest a type and severity.
          Don't include names or phone numbers.</p>
        @if (suggestion()?.facts?.length) { <p class="hint facts-caption">Responders will see:</p> }
        <app-key-facts [facts]="suggestion()?.facts ?? []" />
        <fieldset>
          <legend>What kind of emergency?
            @if (typeSuggested()) { <span class="suggested">Suggested</span> }
          </legend>
          <div class="choices">
            @for (option of types; track option) {
              <label class="choice">
                <input type="radio" name="type" [value]="option" [ngModel]="type()" (ngModelChange)="pickType($event)" />
                <span>{{ label(option) }}</span>
              </label>
            }
          </div>
        </fieldset>
        <fieldset>
          <legend>How serious is it?
            @if (severitySuggested()) { <span class="suggested">Suggested</span> }
          </legend>
          <div class="choices">
            @for (option of severities; track option) {
              <label class="choice" [attr.data-severity]="option">
                <input type="radio" name="severity" [value]="option" [ngModel]="severity()"
                  (ngModelChange)="pickSeverity($event)" />
                <span>{{ label(option) }}</span>
              </label>
            }
          </div>
        </fieldset>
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
  /** Wait this long after the last key press before asking for a suggestion. */
  static readonly PAUSE_MS = 800;
  static readonly MIN_LENGTH = 15;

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

  /** The latest suggestion for the current description, if any. */
  protected readonly suggestion = signal<Triage | null>(null);
  /** A choice made by hand is never replaced by a suggestion. */
  private readonly typePicked = signal(false);
  private readonly severityPicked = signal(false);
  protected readonly typeSuggested = computed(() =>
    !this.typePicked() && !!this.suggestion() && this.type() === this.suggestion()!.type);
  protected readonly severitySuggested = computed(() =>
    !this.severityPicked() && !!this.suggestion() && this.severity() === this.suggestion()!.severity);

  private timer: ReturnType<typeof setTimeout> | undefined;
  /** Only the answer to the latest request counts, even if an older one arrives last. */
  private asked = 0;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.timer));
  }

  protected describe(text: string) {
    this.description.set(text);
    clearTimeout(this.timer);
    if (text.trim().length < Report.MIN_LENGTH) {
      this.asked++;
      this.use(null); // The old suggestion was about a text that is gone.
      return;
    }
    this.timer = setTimeout(() => this.suggest(text.trim()), Report.PAUSE_MS);
  }

  protected pickType(type: AlertType) {
    this.typePicked.set(true);
    this.type.set(type);
  }

  protected pickSeverity(severity: Severity) {
    this.severityPicked.set(true);
    this.severity.set(severity);
  }

  /** Errors are ignored: the citizen can always choose the type and severity themselves. */
  private suggest(text: string) {
    const request = ++this.asked;
    this.api.triage(text).subscribe({
      next: (suggestion) => {
        if (request === this.asked) {
          this.use(suggestion);
        }
      },
      error: () => undefined,
    });
  }

  private use(suggestion: Triage | null) {
    this.suggestion.set(suggestion);
    if (!this.typePicked()) {
      this.type.set(suggestion?.type ?? null);
    }
    if (!this.severityPicked()) {
      this.severity.set(suggestion?.severity ?? null);
    }
  }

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
    const alert: NewAlert = {
      type: this.type()!, severity: this.severity()!, description: this.description(), ...this.place()!,
    };
    const suggestion = this.suggestion();
    if (suggestion) {
      Object.assign(alert, {
        triageSource: suggestion.source, suggestedType: suggestion.type, suggestedSeverity: suggestion.severity,
        keyFacts: suggestion.facts,
      });
    }
    this.api.report(alert).subscribe({
      next: () => this.router.navigate(['/my-alerts'], { queryParams: { reported: true } }),
      error: (error) => {
        this.busy.set(false);
        this.error.set(explain(error));
      },
    });
  }
}
