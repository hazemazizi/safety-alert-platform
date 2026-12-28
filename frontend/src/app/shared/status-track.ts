import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Alert } from '../core/models';
import { ago, duration } from './time';

/** The three stops of every alert, with how long each one took. */
@Component({
  selector: 'app-status-track',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ol class="track">
      @for (stop of stops(); track stop.name) {
        <li [class.done]="stop.done">
          <strong>{{ stop.name }}</strong>
          <span>{{ stop.note }}</span>
        </li>
      }
    </ol>
  `,
})
export class StatusTrack {
  readonly alert = input.required<Alert>();

  protected readonly stops = computed(() => {
    const { createdAt, acknowledgedAt, resolvedAt } = this.alert();
    const after = (iso: string) => `after ${duration(Date.parse(iso) - Date.parse(createdAt))}`;
    return [
      { name: 'Reported', done: true, note: ago(createdAt) },
      { name: 'Acknowledged', done: !!acknowledgedAt, note: acknowledgedAt ? after(acknowledgedAt) : 'waiting' },
      { name: 'Resolved', done: !!resolvedAt, note: resolvedAt ? after(resolvedAt) : 'not yet' },
    ];
  });
}
