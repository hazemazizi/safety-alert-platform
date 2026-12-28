import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { Api } from '../core/api';
import { explain } from '../core/errors';
import { AlertType, DailyCount, ResponseTime, ResponseTimes, Summary, label } from '../core/models';
import { BarChart } from '../shared/chart';
import { duration } from '../shared/time';

@Component({
  selector: 'app-dashboard',
  imports: [BarChart],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page wide">
      <h1>Dashboard</h1>
      @if (error()) {
        <p class="error" role="alert">{{ error() }}</p>
        <button type="button" class="secondary" (click)="load()">Try again</button>
      }
      @if (data(); as data) {
        <dl class="figures">
          <div class="open"><dt>Open</dt><dd>{{ data.summary.byStatus.OPEN }}</dd></div>
          <div><dt>Acknowledged</dt><dd>{{ data.summary.byStatus.ACKNOWLEDGED }}</dd></div>
          <div><dt>Resolved</dt><dd>{{ data.summary.byStatus.RESOLVED }}</dd></div>
          <div class="total"><dt>All alerts</dt><dd>{{ data.summary.total }}</dd></div>
        </dl>
        <div class="boards">
          <section class="board broad">
            <h2>Alerts reported in the last 14 days</h2>
            <app-bar-chart category="Day" [bars]="days()" />
          </section>
          <section class="board">
            <h2>Response times</h2>
            <table class="times">
              <thead><tr><th scope="col">From report to</th><th scope="col">Median</th><th scope="col">Average</th></tr></thead>
              <tbody>
                <tr><th scope="row">Acknowledged</th>
                  <td>{{ minutes(data.times.acknowledge, 'medianMinutes') }}</td>
                  <td>{{ minutes(data.times.acknowledge, 'averageMinutes') }}</td></tr>
                <tr><th scope="row">Resolved</th>
                  <td>{{ minutes(data.times.resolve, 'medianMinutes') }}</td>
                  <td>{{ minutes(data.times.resolve, 'averageMinutes') }}</td></tr>
              </tbody>
            </table>
            <p class="hint">Half of all alerts are faster than the median.</p>
          </section>
          <section class="board">
            <h2>Alerts by type</h2>
            <app-bar-chart category="Type" [bars]="types()" [horizontal]="true" />
          </section>
        </div>
      } @else if (!error()) {
        <p class="loading" role="status">Loading the statistics…</p>
      }
    </section>
  `,
})
export class Dashboard {
  private readonly api = inject(Api);

  protected readonly data = signal<{ summary: Summary; trend: DailyCount[]; times: ResponseTimes } | null>(null);
  protected readonly error = signal('');

  protected readonly days = computed(() => (this.data()?.trend ?? []).map(({ date, count }) => ({
    label: new Date(`${date}T00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' }),
    value: count,
  })));
  protected readonly types = computed(() => Object.entries(this.data()?.summary.byType ?? {})
    .map(([type, count]) => ({ label: label(type as AlertType), value: count })));

  constructor() {
    this.load();
  }

  protected load() {
    this.error.set('');
    forkJoin({ summary: this.api.summary(), trend: this.api.trend(), times: this.api.responseTimes() }).subscribe({
      next: (data) => this.data.set(data),
      error: (error) => this.error.set(explain(error)),
    });
  }

  protected minutes(time: ResponseTime, kind: keyof ResponseTime): string {
    const value = time[kind];
    return value === null ? 'No data' : duration(value * 60_000);
  }
}
