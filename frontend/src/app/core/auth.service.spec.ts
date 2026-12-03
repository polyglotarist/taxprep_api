import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService, decode } from './auth.service';

/** Builds an unsigned JWT with the given claims (the browser never checks signatures). */
export function fakeJwt(claims: object): string {
  const encode = (o: object) => btoa(JSON.stringify(o)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  return `${encode({ alg: 'HS256' })}.${encode(claims)}.signature`;
}

const inOneHour = () => Math.floor(Date.now() / 1000) + 3600;

describe('AuthService', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('decodes email, roles and expiry from the token', () => {
    expect(decode(fakeJwt({ sub: 'admin@taxprep.test', roles: ['ADMIN'], exp: 123 })))
      .toEqual({ email: 'admin@taxprep.test', roles: ['ADMIN'], expiresAt: 123 });
    expect(decode('not-a-jwt')).toBeNull();
  });

  it('logs in, keeps the token for the tab and logs out', () => {
    const auth = TestBed.inject(AuthService);
    const token = fakeJwt({ sub: 'preparer@taxprep.test', roles: ['PREPARER'], exp: inOneHour() });

    auth.login('preparer@taxprep.test', 'Admin123!').subscribe();
    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({ email: 'preparer@taxprep.test', password: 'Admin123!' });
    req.flush({ accessToken: token, tokenType: 'Bearer', expiresInSeconds: 3600 });

    expect(auth.isLoggedIn()).toBe(true);
    expect(auth.hasAnyRole('PREPARER', 'ADMIN')).toBe(true);
    expect(auth.hasAnyRole('ADMIN')).toBe(false);
    expect(sessionStorage.getItem('taxprep.token')).toBe(token);

    auth.logout(false);
    expect(auth.isLoggedIn()).toBe(false);
    expect(sessionStorage.getItem('taxprep.token')).toBeNull();
  });

  it('ignores an expired stored token', () => {
    sessionStorage.setItem('taxprep.token', fakeJwt({ sub: 'x', roles: [], exp: 1 }));
    const auth = TestBed.inject(AuthService);
    expect(auth.isLoggedIn()).toBe(false);
    expect(auth.accessToken()).toBeNull();
  });
});
