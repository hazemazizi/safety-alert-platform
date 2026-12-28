import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Auth } from './auth';
import { authInterceptor } from './auth.interceptor';
import { allow } from './guards';
import { Role } from './models';

@Component({ template: '' })
class Empty {}

function token(role: Role, expiresInSeconds = 3600): string {
  const claims = { sub: 'user-1', role, exp: Math.floor(Date.now() / 1000) + expiresInSeconds };
  return `header.${btoa(JSON.stringify(claims))}.signature`;
}

describe('signing in', () => {
  let http: HttpTestingController;
  let auth: Auth;
  let router: Router;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'login', component: Empty },
          { path: 'report', component: Empty, canActivate: [allow('CITIZEN')] },
          { path: 'nearby', component: Empty, canActivate: [allow('RESPONDER', 'ADMIN')] },
          { path: 'users', component: Empty, canActivate: [allow('ADMIN')] },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(Auth);
    router = TestBed.inject(Router);
  });

  function signIn(role: Role, expiresInSeconds?: number) {
    auth.login('someone@example.com', 'password').subscribe();
    http.expectOne('/api/auth/login').flush({ accessToken: token(role, expiresInSeconds) });
  }

  it('reads the role from the token and sends the token with API calls', () => {
    signIn('RESPONDER');
    expect(auth.role()).toBe('RESPONDER');
    expect(auth.home()).toBe('/nearby');

    TestBed.inject(HttpClient).get('/api/alerts/mine').subscribe();
    const request = http.expectOne('/api/alerts/mine').request;
    expect(request.headers.get('Authorization')).toBe(`Bearer ${auth.token()}`);
  });

  it('sends people without a session to the sign-in page', async () => {
    await router.navigateByUrl('/report');
    expect(router.url).toBe('/login');
  });

  it('keeps each role on its own pages', async () => {
    signIn('CITIZEN');
    await router.navigateByUrl('/users');
    expect(router.url).toBe('/report');
    await router.navigateByUrl('/nearby');
    expect(router.url).toBe('/report');
  });

  it('does not use an expired token', async () => {
    signIn('CITIZEN', -1);
    expect(auth.token()).toBeNull();
    await router.navigateByUrl('/report');
    expect(router.url).toBe('/login');
  });

  it('signs out when the server refuses the token', async () => {
    signIn('CITIZEN');
    TestBed.inject(HttpClient).get('/api/alerts/mine').subscribe({ error: () => undefined });
    http.expectOne('/api/alerts/mine').flush(null, { status: 401, statusText: 'Unauthorized' });
    await vi.waitFor(() => expect(router.url).toBe('/login?expired=true'));
    expect(auth.role()).toBeNull();
  });
});
