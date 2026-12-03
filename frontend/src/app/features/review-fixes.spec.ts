import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { ApiError } from '../core/api-error';
import { AuthService } from '../core/auth.service';
import { setup, storeSession } from '../core/testing';

const category = { id: 2, name: 'Novela' };
const book = (id: number) => ({
  id, isbn: '9780000000011', title: `Libro ${id}`, author: 'Autora', description: null, price: 10, stock: 4,
  coverUrl: null, available: true, enabled: true, category,
});
const cart = {
  items: [{ bookId: 3, title: 'Faro', unitPrice: 10, quantity: 1, subtotal: 10, stock: 4, available: true }],
  total: 10,
};
const order = (id: number, status: string) => ({
  id, status, total: 10, createdAt: '2026-12-01T12:00:00Z', shippingName: 'Ana', shippingAddress: 'Calle 1', items: [],
});
const down = { status: 503, statusText: 'Unavailable' };

describe('correcciones de la revisión', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(() => sessionStorage.clear());

  async function open(url: string, role: 'CUSTOMER' | 'ADMIN' = 'CUSTOMER'): Promise<HTMLElement> {
    storeSession(role);
    http = setup(routes);
    harness = await RouterTestingHarness.create(url);
    return harness.routeNativeElement!;
  }

  async function settle(): Promise<void> {
    await harness.fixture.whenStable();
    harness.detectChanges();
  }

  const click = (root: HTMLElement, text: string) =>
    [...root.querySelectorAll('button')].find((b) => b.textContent!.trim() === text)!.click();

  it('avisa que la cuenta existe si falla el inicio de sesión tras registrarse', () => {
    http = setup();
    let error: ApiError | undefined;
    TestBed.inject(AuthService).register('a@example.com', 'secreta123', 'Ana').subscribe({ error: (e) => (error = e) });
    http.expectOne('/api/v1/auth/register').flush({});
    http.expectOne('/api/v1/auth/login').flush({ detail: 'Caído' }, down);
    expect(error?.status).toBe(503);
    expect(error?.detail).toContain('Tu cuenta ya se creó');
    expect(error?.detail).toContain('Caído');
  });

  it('una carga inicial tardía no pisa la recarga de categorías', async () => {
    const page = await open('/admin/categories', 'ADMIN');
    const initial = http.expectOne('/api/v1/categories');
    const input = page.querySelector('input')!;
    input.value = 'Nueva';
    input.dispatchEvent(new Event('input'));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/v1/admin/categories').flush({ id: 9, name: 'Nueva' });
    http.expectOne('/api/v1/categories').flush([{ id: 9, name: 'Nueva' }]);
    initial.flush([]);
    await settle();
    expect(page.textContent).toContain('Nueva');
    expect(page.textContent).not.toContain('No hay categorías');
  });

  it('el detalle descarta el resultado de agregar otro libro', async () => {
    const page = await open('/books/3');
    http.expectOne('/api/v1/books/3').flush(book(3));
    await settle();
    click(page, 'Agregar al carrito');
    const add = http.expectOne('/api/v1/cart/items');
    await TestBed.inject(Router).navigateByUrl('/books/4');
    http.expectOne('/api/v1/books/4').flush(book(4));
    add.flush(cart);
    await settle();
    expect(page.textContent).toContain('Libro 4');
    expect(page.textContent).not.toContain('Ver carrito');
    expect(page.querySelector<HTMLButtonElement>('button.buy')!.disabled).toBe(false);
  });

  it('el checkout permite reintentar si falla la carga con un carrito previo', async () => {
    const page = await open('/checkout');
    // La primera es la de la página; las demás, la carga automática del carrito
    const [own, ...rest] = http.match('/api/v1/cart');
    rest.forEach((r) => r.flush(cart));
    own.flush({ detail: 'Caído' }, down);
    await settle();
    click(page, 'Reintentar');
    http.expectOne('/api/v1/cart').flush(cart);
  });

  it('ante una respuesta perdida del checkout remite a los pedidos', async () => {
    const page = await open('/checkout');
    http.match('/api/v1/cart').forEach((r) => r.flush(cart));
    await settle();
    const address = page.querySelector('textarea')!;
    address.value = 'Calle 1';
    address.dispatchEvent(new Event('input'));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/v1/orders').error(new ProgressEvent('error'));
    http.expectOne('/api/v1/cart').flush({ items: [], total: 0 });
    await settle();
    expect(page.textContent).toContain('No pudimos confirmar');
    expect(page.querySelector('a[href="/orders"]')).not.toBeNull();
  });

  it('la respuesta de un pedido anterior no reemplaza al de la URL', async () => {
    const page = await open('/orders/7');
    http.expectOne('/api/v1/orders/7').flush(order(7, 'PENDING'));
    await settle();
    click(page, 'Pagar (simulado)');
    const pay = http.expectOne('/api/v1/orders/7/pay');
    await TestBed.inject(Router).navigateByUrl('/orders/8');
    http.expectOne('/api/v1/orders/8').flush(order(8, 'PENDING'));
    pay.flush(order(7, 'PAID'));
    await settle();
    expect(page.textContent).toContain('Pedido #8');
  });

  it('ante un ajuste de stock sin respuesta vuelve a leer el stock', async () => {
    const page = await open('/admin/books/3', 'ADMIN');
    http.expectOne('/api/v1/categories').flush([category]);
    http.expectOne('/api/v1/admin/books/3').flush(book(3));
    await settle();
    const delta = page.querySelector<HTMLInputElement>('[formcontrolname="delta"]')!;
    delta.value = '5';
    delta.dispatchEvent(new Event('input'));
    click(page, 'Ajustar stock');
    http.expectOne('/api/v1/admin/books/3/stock').error(new ProgressEvent('error'));
    http.expectOne('/api/v1/admin/books/3').flush({ ...book(3), stock: 9 });
    await settle();
    expect(page.textContent).toContain('El stock actual es 9');
    expect(delta.value).toBe('');
  });
});
