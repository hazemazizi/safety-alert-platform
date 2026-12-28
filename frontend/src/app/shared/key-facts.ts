import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** The short facts a responder should see first, as plain text. */
@Component({
  selector: 'app-key-facts',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (facts().length) {
      <ul class="facts" aria-label="Key facts">
        @for (fact of facts(); track $index) { <li>{{ fact }}</li> }
      </ul>
    }
  `,
})
export class KeyFacts {
  readonly facts = input<string[]>([]);
}
