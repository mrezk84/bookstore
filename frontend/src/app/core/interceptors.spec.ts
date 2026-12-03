import { HttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { ApiError } from './api-error';
import { AuthService } from './auth.service';
import { BookService } from './book.service';
import { CategoryService } from './category.service';
import { setup, storeSession } from './testing';

describe('interceptores', () => {
  beforeEach(() => {
    sessionStorage.clear();
    storeSession();
  });

  it('agrega el token solo a la API propia', () => {
    const http = setup();
    const client = TestBed.inject(HttpClient);
    for (const url of ['https://example.com/api/v1/books', '//example.com/api/v1/books', '/api/v1x', '/otra']) {
      client.get(url).subscribe();
      expect(http.expectOne(url).request.headers.has('Authorization')).toBe(false);
    }
    client.get('/api/v1/cart').subscribe();
    expect(http.expectOne('/api/v1/cart').request.headers.get('Authorization')).toBe('Bearer token-1');
  });

  it('ante 401 cierra sesión y redirige al login con returnUrl', () => {
    const http = setup();
    const router = TestBed.inject(Router);
    vi.spyOn(router, 'url', 'get').mockReturnValue('/orders/7');
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    TestBed.inject(HttpClient).get('/api/v1/orders/7').subscribe({ error: () => undefined });
    http.expectOne('/api/v1/orders/7').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/orders/7' } });
  });

  it('no redirige por un 401 del login y normaliza ProblemDetail', () => {
    const http = setup();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');
    let error: ApiError | undefined;
    TestBed.inject(HttpClient).post('/api/v1/auth/login', {}).subscribe({ error: (e) => (error = e) });
    http.expectOne('/api/v1/auth/login').flush(
      { code: 'INVALID_CREDENTIALS', detail: 'Email o contraseña incorrectos' },
      { status: 401, statusText: 'Unauthorized' },
    );
    expect(navigate).not.toHaveBeenCalled();
    expect(error).toBeInstanceOf(ApiError);
    expect(error?.code).toBe('INVALID_CREDENTIALS');
    expect(error?.errors).toEqual([]);
  });

  it('pide las categorías sin token y un 401 suyo no cierra la sesión', () => {
    const http = setup();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');
    TestBed.inject(CategoryService).list().subscribe({ error: () => undefined });
    const request = http.expectOne('/api/v1/categories');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(true);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('un 401 de un token anterior no cierra la sesión actual', () => {
    const http = setup();
    const auth = TestBed.inject(AuthService);
    TestBed.inject(HttpClient).get('/api/v1/orders').subscribe({ error: () => undefined });
    const old = http.expectOne('/api/v1/orders');
    auth.login('ana@example.com', 'secreta123').subscribe();
    http.expectOne('/api/v1/auth/login').flush({
      accessToken: 'token-2', tokenType: 'Bearer', expiresIn: 3600,
      user: { id: 1, email: 'ana@example.com', fullName: 'Ana', role: 'CUSTOMER' },
    });
    old.flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.token()).toBe('token-2');
  });

  it('lee el catálogo sin token y el administrador sí lo envía', () => {
    const http = setup();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');
    const books = TestBed.inject(BookService);
    books.list({ sort: 'createdAt,desc' }).subscribe({ error: () => undefined });
    books.get(3).subscribe();
    const list = http.expectOne((r) => r.url === '/api/v1/books');
    expect(list.request.headers.has('Authorization')).toBe(false);
    expect(http.expectOne('/api/v1/books/3').request.headers.has('Authorization')).toBe(false);
    list.flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(true);
    expect(navigate).not.toHaveBeenCalled();

    books.adminGet(3).subscribe();
    expect(http.expectOne('/api/v1/admin/books/3').request.headers.get('Authorization')).toBe('Bearer token-1');
  });
});
