import {
  ChangeDetectionStrategy, Component, ElementRef, OnDestroy, effect, input, viewChild,
} from '@angular/core';
import {
  BarController, BarElement, CategoryScale, Chart, ChartConfiguration, LinearScale, Tooltip,
} from 'chart.js';

Chart.register(BarController, BarElement, CategoryScale, LinearScale, Tooltip);

export interface Bar {
  label: string;
  value: number;
}

const INK = '#4a5d6b';
const GRID = '#e3e9ec';
const NIGHT = '#0f2536';

/** One series of bars. The same numbers are in a table below it, for screen readers and exact values. */
@Component({
  selector: 'app-bar-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="chart" [class.tall]="horizontal()"><canvas #canvas aria-hidden="true"></canvas></div>
    <details>
      <summary>Show as table</summary>
      <table>
        <thead><tr><th scope="col">{{ category() }}</th><th scope="col">Alerts</th></tr></thead>
        <tbody>
          @for (bar of bars(); track bar.label) {
            <tr><td>{{ bar.label }}</td><td>{{ bar.value }}</td></tr>
          }
        </tbody>
      </table>
    </details>
  `,
})
export class BarChart implements OnDestroy {
  readonly bars = input.required<Bar[]>();
  readonly category = input.required<string>();
  readonly horizontal = input(false);

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: Chart;

  constructor() {
    effect(() => {
      this.chart?.destroy();
      this.chart = new Chart(this.canvas().nativeElement, this.config());
    });
  }

  ngOnDestroy() {
    this.chart?.destroy();
  }

  private config(): ChartConfiguration<'bar'> {
    const font = { family: 'Atkinson Hyperlegible', size: 14 };
    const values = {
      beginAtZero: true,
      border: { display: false },
      grid: { color: GRID },
      ticks: { color: INK, font, precision: 0, maxTicksLimit: 5 },
    };
    const categories = {
      border: { color: GRID },
      grid: { display: false },
      ticks: { color: INK, font, maxRotation: 0, autoSkipPadding: 12 },
    };
    return {
      type: 'bar',
      data: {
        labels: this.bars().map((bar) => bar.label),
        datasets: [{
          label: 'Alerts',
          data: this.bars().map((bar) => bar.value),
          backgroundColor: NIGHT,
          borderRadius: 4,
          maxBarThickness: 22,
        }],
      },
      options: {
        animation: false,
        maintainAspectRatio: false,
        indexAxis: this.horizontal() ? 'y' : 'x',
        interaction: { mode: 'index', axis: this.horizontal() ? 'y' : 'x', intersect: false },
        scales: this.horizontal() ? { x: values, y: categories } : { x: categories, y: values },
        plugins: { tooltip: { displayColors: false, bodyFont: font, titleFont: font } },
      },
    };
  }
}
