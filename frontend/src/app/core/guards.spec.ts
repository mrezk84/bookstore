import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, CanActivateFn, RouterStateSnapshot, UrlTree } from '@angular/router';
import { adminGuard, customerGuard, guestGuard } from './guards';
import { safeReturnUrl } from './return-url';
import { setup, storeSession } from './testing';

function run(guard: CanActivateFn, url = '/cart'): string | boolean {
  const result = TestBed.runInInjectionContext(() =>
    guard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
  );
  return result instanceof UrlTree ? result.toString() : (result as boolean);
}

describe('guards', () => {
  beforeEach(() => sessionStorage.clear());

  it('sin sesión envía al login con returnUrl', () => {
    setup();
    expect(run(customerGuard)).toBe('/login?returnUrl=%2Fcart');
    expect(run(guestGuard)).toBe(true);
  });

  it('con un token vencido también envía al login', () => {
    storeSession('CUSTOMER', Date.now() - 1);
    setup();
    expect(run(customerGuard)).toBe('/login?returnUrl=%2Fcart');
  });

  it('filtra por rol', () => {
    storeSession('CUSTOMER');
    setup();
    expect(run(customerGuard)).toBe(true);
    expect(run(adminGuard, '/admin/books')).toBe('/');
    expect(run(guestGuard)).toBe('/');
  });

  it('solo acepta returnUrl internos', () => {
    expect(safeReturnUrl('/orders/1')).toBe('/orders/1');
    for (const url of ['https://example.com', '//example.com', '/\\example.com', '/login', null]) {
      expect(safeReturnUrl(url)).toBeNull();
    }
  });
});
