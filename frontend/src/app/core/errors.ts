import { HttpErrorResponse } from '@angular/common/http';

const FIELDS: Record<string, string> = {
  email: 'Email', password: 'Password', fullName: 'Full name', phone: 'Phone', name: 'Name',
  relationship: 'Relationship', description: 'Description', lat: 'Location', lng: 'Location',
};

/** Turns a failed request into a sentence that says what to do next. */
export function explain(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'Something went wrong in the app. Reload the page and try again.';
  }
  if (error.status === 0 || error.status >= 500) {
    return 'The server is not answering. Check your connection and try again in a moment.';
  }
  const fields = error.error?.errors as Record<string, string> | undefined;
  if (fields) {
    return Object.entries(fields).map(([field, problem]) => `${FIELDS[field] ?? field} ${problem}.`).join(' ');
  }
  if (error.status === 403 && error.url?.includes('/api/auth/')) {
    return 'The server does not accept requests from this address. Open the app from its usual address and try again.';
  }
  if (error.status === 403) {
    return 'Your account is not allowed to do this.';
  }
  return error.error?.detail ? `${error.error.detail}.` : 'The request was refused. Check it and try again.';
}
