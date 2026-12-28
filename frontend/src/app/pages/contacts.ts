import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Api } from '../core/api';
import { explain } from '../core/errors';
import { Contact } from '../core/models';

@Component({
  selector: 'app-contacts',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>Emergency contacts</h1>
      <p>The people you want to reach first. Only you can see this list.</p>
      @if (contacts(); as contacts) {
        <ul class="rows">
          @for (contact of contacts; track contact.id) {
            <li class="line">
              <div>
                <strong>{{ contact.name }}</strong>
                @if (contact.relationship) { <span class="hint">{{ contact.relationship }}</span> }
              </div>
              <a [href]="'tel:' + contact.phone.replaceAll(' ', '')">{{ contact.phone }}</a>
              <button type="button" class="plain" (click)="remove(contact)"
                [attr.aria-label]="'Remove ' + contact.name">Remove</button>
            </li>
          } @empty {
            <li class="empty">No contacts yet. Add the first one below.</li>
          }
        </ul>
      } @else if (!error()) {
        <p class="loading" role="status">Loading your contacts…</p>
      }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      <form #form="ngForm" class="inline" (ngSubmit)="add(form)">
        <h2>Add a contact</h2>
        <label>Name <input name="name" ngModel maxlength="100" required /></label>
        <label>Phone <input type="tel" name="phone" ngModel required pattern="\\+?[0-9 ]{6,19}" /></label>
        <label>Relationship (optional) <input name="relationship" ngModel maxlength="50" /></label>
        <button type="submit" [disabled]="busy() || form.invalid">Add contact</button>
      </form>
    </section>
  `,
})
export class Contacts {
  private readonly api = inject(Api);

  protected readonly contacts = signal<Contact[] | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  constructor() {
    this.load();
  }

  protected add(form: NgForm) {
    this.busy.set(true);
    this.api.addContact(form.value).subscribe({
      next: () => {
        form.resetForm();
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  protected remove(contact: Contact) {
    this.api.deleteContact(contact.id).subscribe({ next: () => this.load(), error: (error) => this.fail(error) });
  }

  private load() {
    this.api.contacts().subscribe({
      next: (contacts) => {
        this.contacts.set(contacts);
        this.busy.set(false);
        this.error.set('');
      },
      error: (error) => this.fail(error),
    });
  }

  private fail(error: unknown) {
    this.busy.set(false);
    this.error.set(explain(error));
  }
}
