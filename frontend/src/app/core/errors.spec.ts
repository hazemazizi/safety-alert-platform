import { HttpErrorResponse } from '@angular/common/http';
import { explain } from './errors';

describe('explain', () => {
  it('names each invalid field', () => {
    const error = new HttpErrorResponse({ status: 400, error: { errors: { phone: 'must be a valid phone number' } } });
    expect(explain(error)).toBe('Phone must be a valid phone number.');
  });

  it('uses the reason the service gives', () => {
    const error = new HttpErrorResponse({ status: 409, error: { detail: 'Email is already registered' } });
    expect(explain(error)).toBe('Email is already registered.');
  });

  it('says when the server cannot be reached', () => {
    expect(explain(new HttpErrorResponse({ status: 503 }))).toContain('The server is not answering');
  });
});
