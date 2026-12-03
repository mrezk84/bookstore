import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Routes, provideRouter, withComponentInputBinding } from '@angular/router';
import { appConfig } from '../app.config';
import { SESSION_KEY } from './auth.service';
import { authInterceptor, errorInterceptor } from './interceptors';
import { Role } from './models';

export function storeSession(role: Role = 'CUSTOMER', expiresAt = Date.now() + 60_000): void {
  const user = { id: 1, email: 'ana@example.com', fullName: 'Ana', role };
  sessionStorage.setItem(SESSION_KEY, JSON.stringify({ accessToken: 'token-1', expiresAt, user }));
}

/** Configuración común: la de la app (locale, moneda) con HTTP simulado. */
export function setup(routes: Routes = []): HttpTestingController {
  TestBed.configureTestingModule({
    providers: [
      ...appConfig.providers,
      provideRouter(routes, withComponentInputBinding()),
      provideHttpClient(withInterceptors([authInterceptor, errorInterceptor])),
      provideHttpClientTesting(),
    ],
  });
  return TestBed.inject(HttpTestingController);
}
