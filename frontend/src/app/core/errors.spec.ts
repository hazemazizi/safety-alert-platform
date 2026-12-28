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

  it('does not blame the account when signing in is refused', () => {
    const refused = (url: string) => explain(new HttpErrorResponse({ status: 403, url }));
    expect(refused('/api/auth/login')).toContain('does not accept requests from this address');
    expect(refused('/api/users')).toBe('Your account is not allowed to do this.');
  });

  it('says when the server cannot be reached', () => {
    expect(explain(new HttpErrorResponse({ status: 503 }))).toContain('The server is not answering');
  });
});
