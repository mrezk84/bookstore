import { TestBed } from '@angular/core/testing';
import { AuthService, SESSION_KEY } from './auth.service';
import { setup, storeSession } from './testing';

const user = { id: 1, email: 'ana@example.com', fullName: 'Ana', role: 'CUSTOMER' as const };

describe('AuthService', () => {
  beforeEach(() => sessionStorage.clear());

  it('restaura una sesión vigente', () => {
    storeSession();
    setup();
    const auth = TestBed.inject(AuthService);
    expect(auth.isLoggedIn()).toBe(true);
    expect(auth.token()).toBe('token-1');
  });

  it('descarta un token vencido o contenido corrupto', () => {
    storeSession('CUSTOMER', Date.now() - 1);
    setup();
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(false);
    expect(sessionStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('guarda la sesión al entrar y la borra al salir', () => {
    const http = setup();
    const auth = TestBed.inject(AuthService);
    auth.login('ana@example.com', 'secreta123').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ accessToken: 't', tokenType: 'Bearer', expiresIn: 3600, user });
    expect(auth.currentUser()).toEqual(user);
    expect(sessionStorage.getItem(SESSION_KEY)).toContain('"accessToken":"t"');
    auth.logout();
    expect(auth.isLoggedIn()).toBe(false);
    expect(sessionStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('inicia sesión después de registrar', () => {
    const http = setup();
    TestBed.inject(AuthService).register('ana@example.com', 'secreta123', 'Ana').subscribe();
    http.expectOne('/api/v1/auth/register').flush(user);
    http.expectOne('/api/v1/auth/login').flush({ accessToken: 't', tokenType: 'Bearer', expiresIn: 3600, user });
    http.verify();
  });
});
