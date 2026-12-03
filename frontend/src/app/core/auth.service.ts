import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, map, switchMap, tap, throwError } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthResponse, User } from './models';

export const SESSION_KEY = 'bookstore.session';

interface Session { accessToken: string; expiresAt: number; user: User }

export class RegistrationLoginError extends Error {
  constructor(cause: unknown) {
    super('Tu cuenta ya fue creada. Inicia sesión para continuar.', { cause });
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly session = signal<Session | null>(restore());

  readonly currentUser = computed(() => this.session()?.user ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);
  readonly isAdmin = computed(() => this.currentUser()?.role === 'ADMIN');
  readonly isCustomer = computed(() => this.currentUser()?.role === 'CUSTOMER');

  /** Token vigente; si venció, descarta la sesión. */
  token(): string | null {
    const session = this.session();
    if (session && session.expiresAt <= Date.now()) {
      this.logout();
      return null;
    }
    return session?.accessToken ?? null;
  }

  login(email: string, password: string): Observable<User> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/auth/login`, { email, password }).pipe(
      tap((response) => this.start(response)),
      map((response) => response.user),
    );
  }

  /** El registro no devuelve token, así que inicia sesión a continuación. */
  register(email: string, password: string, fullName: string): Observable<User> {
    return this.http
      .post<User>(`${environment.apiUrl}/auth/register`, { email, password, fullName })
      .pipe(switchMap(() => this.login(email, password).pipe(
        catchError((cause: unknown) => throwError(() => new RegistrationLoginError(cause))),
      )));
  }

  logout(): void {
    sessionStorage.removeItem(SESSION_KEY);
    this.session.set(null);
  }

  private start({ accessToken, expiresIn, user }: AuthResponse): void {
    const session = { accessToken, user, expiresAt: Date.now() + expiresIn * 1000 };
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
    this.session.set(session);
  }
}

function restore(): Session | null {
  try {
    const session = JSON.parse(sessionStorage.getItem(SESSION_KEY) ?? 'null') as Session | null;
    if (session?.accessToken && session.user && session.expiresAt > Date.now()) {
      return session;
    }
  } catch {
    // Contenido corrupto: se descarta
  }
  sessionStorage.removeItem(SESSION_KEY);
  return null;
}
