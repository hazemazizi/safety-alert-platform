import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Alert, label } from '../core/models';

/** Type and severity, the same way everywhere. */
@Component({
  selector: 'app-alert-title',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2>{{ label(alert().type) }}</h2>
    <span class="severity" [attr.data-severity]="alert().severity" [attr.data-status]="alert().status">{{ label(alert().severity) }}</span>
  `,
})
export class AlertTitle {
  readonly alert = input.required<Alert>();
  protected readonly label = label;
}
