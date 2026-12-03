import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { authInterceptor } from './auth.interceptor';
import { fakeJwt } from './auth.service.spec';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  const token = fakeJwt({ sub: 'preparer@taxprep.test', roles: ['PREPARER'], exp: Math.floor(Date.now() / 1000) + 3600 });

  beforeEach(() => {
    sessionStorage.setItem('taxprep.token', token);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  it('adds the bearer token to API calls only', () => {
    http.get('/api/v1/clients').subscribe();
    http.get('/assets/logo.svg').subscribe();
    http.post('/api/v1/auth/login', {}).subscribe();

    expect(backend.expectOne('/api/v1/clients').request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    expect(backend.expectOne('/assets/logo.svg').request.headers.has('Authorization')).toBe(false);
    expect(backend.expectOne('/api/v1/auth/login').request.headers.has('Authorization')).toBe(false);
  });

  it('signs out and goes to login on 401', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    http.get('/api/v1/clients').subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/clients').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(sessionStorage.getItem('taxprep.token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
