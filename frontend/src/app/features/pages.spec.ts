import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { setup, storeSession } from '../core/testing';

const category = { id: 2, name: 'Novela' };
const book = {
  id: 3, isbn: '9780000000011', title: 'Faro', author: 'Autora', description: null, price: 15.5, stock: 4,
  coverUrl: null, available: true, enabled: true, category,
};
const cart = {
  items: [{ bookId: 3, title: 'Faro', unitPrice: 15.5, quantity: 2, subtotal: 31, stock: 4, available: true }],
  total: 31,
};
const order = (status: string) => ({
  id: 7, status, total: 31, createdAt: '2026-12-01T12:00:00Z', shippingName: 'Ana', shippingAddress: 'Calle 1', items: [],
});
const emptyPage = { content: [], page: 0, size: 12, totalElements: 0, totalPages: 0 };

let http: HttpTestingController;
let harness: RouterTestingHarness;

async function open(url: string): Promise<HTMLElement> {
  harness = await RouterTestingHarness.create(url);
  return harness.routeNativeElement!;
}

async function settle(): Promise<void> {
  await harness.fixture.whenStable();
  harness.detectChanges();
}

function type(root: HTMLElement, name: string, value: string): void {
  const input = root.querySelector<HTMLInputElement>(`[formcontrolname="${name}"]`)!;
  input.value = value;
  input.dispatchEvent(new Event('input'));
}

function submit(root: HTMLElement): void {
  root.querySelector('form')!.dispatchEvent(new Event('submit'));
}

const buttons = (root: HTMLElement) => [...root.querySelectorAll('button')].map((b) => b.textContent!.trim());

describe('páginas', () => {
  beforeEach(() => {
    sessionStorage.clear();
    http = setup(routes);
  });

  function login(role: 'CUSTOMER' | 'ADMIN'): void {
    TestBed.resetTestingModule();
    storeSession(role);
    http = setup(routes);
  }

  it('el catálogo pide los filtros de la URL y los sigue al navegar', async () => {
    const page = await open('/?q=faro&categoryId=2&sort=price,desc&page=1');
    const first = http.expectOne((r) => r.url === '/api/v1/books').request;
    expect(first.params.get('q')).toBe('faro');
    expect(first.params.get('categoryId')).toBe('2');
    expect(first.params.get('sort')).toBe('price,desc');
    expect(first.params.get('page')).toBe('1');

    await TestBed.inject(Router).navigateByUrl('/?sort=otro&page=-4');
    http.expectOne((r) => r.params.get('sort') === 'createdAt,desc').flush(emptyPage); // Novedades
    const second = http.expectOne((r) => r.url === '/api/v1/books');
    expect(second.request.params.get('sort')).toBe('title,asc');
    expect(second.request.params.get('page')).toBe('0');
    second.flush(emptyPage);
    http.expectOne('/api/v1/categories').flush([category]);
    await settle();
    expect(page.textContent).toContain('No hay libros que coincidan');
    expect(page.textContent).toContain('Limpiar filtros');
  });

  it('el detalle muestra "Libro no encontrado" ante un 404', async () => {
    const page = await open('/books/99');
    http.expectOne('/api/v1/books/99').flush({}, { status: 404, statusText: 'Not Found' });
    await settle();
    expect(page.textContent).toContain('Libro no encontrado');
  });

  it.each([true, false])('el detalle ignora el resultado de agregar otro libro (éxito: %s)', async (success) => {
    login('CUSTOMER');
    const page = await open('/books/3');
    http.expectOne('/api/v1/books/3').flush(book);
    await settle();
    page.querySelector('button')!.click();
    const add = http.expectOne('/api/v1/cart/items');

    await harness.navigateByUrl('/books/4');
    http.expectOne('/api/v1/books/4').flush({ ...book, id: 4, title: 'Otro libro' });
    if (success) {
      add.flush(cart);
    } else {
      add.flush({ detail: 'Falló el agregado' }, { status: 500, statusText: 'Server Error' });
    }
    await settle();
    expect(page.textContent).toContain('Otro libro');
    expect(page.querySelector('[role="status"], [role="alert"]')).toBeNull();
    expect(page.querySelector('button')!.disabled).toBe(false);
  });

  it('el registro valida antes de enviar y muestra EMAIL_TAKEN', async () => {
    const page = await open('/register');
    submit(page);
    http.expectNone('/api/v1/auth/register');
    type(page, 'fullName', 'Ana');
    type(page, 'email', 'ana@example.com');
    type(page, 'password', 'ñ'.repeat(40)); // 80 bytes
    submit(page);
    http.expectNone('/api/v1/auth/register');
    type(page, 'password', 'secreta123');
    submit(page);
    http.expectOne('/api/v1/auth/register').flush(
      { code: 'EMAIL_TAKEN', detail: 'El email ya está registrado' },
      { status: 409, statusText: 'Conflict' },
    );
    await settle();
    expect(page.textContent).toContain('El email ya está registrado');
  });

  it('el registro confirma la creación de la cuenta si falla el inicio de sesión automático', async () => {
    const page = await open('/register');
    type(page, 'fullName', 'Ana');
    type(page, 'email', 'ana@example.com');
    type(page, 'password', 'secreta123');
    submit(page);
    http.expectOne('/api/v1/auth/register').flush({ id: 1 });
    http.expectOne('/api/v1/auth/login').flush(
      { code: 'INVALID_CREDENTIALS', detail: 'Credenciales inválidas' },
      { status: 401, statusText: 'Unauthorized' },
    );
    await settle();
    expect(page.querySelector('[role="alert"]')?.textContent)
      .toContain('Tu cuenta ya fue creada. Inicia sesión para continuar.');
    expect(page.querySelector('a[href="/login"]')).not.toBeNull();
  });

  it('el checkout permite reintentar una carga fallida aunque ya haya un carrito', async () => {
    login('CUSTOMER');
    await open('/cart');
    http.match('/api/v1/cart').forEach((r) => r.flush(cart));
    await harness.navigateByUrl('/checkout');
    const page = harness.routeNativeElement!;
    const confirm = page.querySelector<HTMLButtonElement>('button[type="submit"]')!;
    expect(confirm.disabled).toBe(true);
    http.expectOne('/api/v1/cart').flush({ detail: 'No se pudo cargar' }, { status: 500, statusText: 'Server Error' });
    await settle();
    expect(confirm.disabled).toBe(false);
    expect(buttons(page)).toContain('Reintentar');
    page.querySelector<HTMLButtonElement>('app-error-message button')!.click();
    await settle();
    expect(confirm.disabled).toBe(true);
    expect(buttons(page)).not.toContain('Reintentar');
    http.expectOne('/api/v1/cart').flush({ ...cart, total: 33 });
    await settle();
    expect(confirm.disabled).toBe(false);
    expect(page.textContent).toContain('33,00');
  });

  it('el checkout envía el total visible, una sola vez, y recarga si cambió', async () => {
    login('CUSTOMER');
    const page = await open('/checkout');
    http.match('/api/v1/cart').forEach((r) => r.flush(cart));
    await settle();
    type(page, 'shippingAddress', 'Calle 123');
    submit(page);
    submit(page);
    const request = http.expectOne('/api/v1/orders');
    expect(request.request.body).toEqual({ shippingName: 'Ana', shippingAddress: 'Calle 123', expectedTotal: 31 });
    request.flush({ code: 'TOTAL_CHANGED', detail: '' }, { status: 409, statusText: 'Conflict' });
    http.expectOne('/api/v1/cart').flush({ ...cart, total: 33 });
    await settle();
    expect(page.textContent).toContain('El total cambió');
    expect(page.textContent).toContain('33,00');
  });

  it('pagar y cancelar solo aparecen en un pedido pendiente', async () => {
    login('CUSTOMER');
    const page = await open('/orders/7');
    http.expectOne('/api/v1/orders/7').flush(order('PENDING'));
    await settle();
    expect(buttons(page)).toEqual(['Pagar (simulado)', 'Cancelar pedido']);
    page.querySelector('button')!.click();
    http.expectOne('/api/v1/orders/7/pay').flush(order('PAID'));
    await settle();
    expect(buttons(page)).toEqual([]);
  });

  it.each([true, false])('un pedido anterior no reemplaza al actual (recarga por conflicto: %s)', async (conflict) => {
    login('CUSTOMER');
    const page = await open('/orders/7');
    http.expectOne('/api/v1/orders/7').flush(order('PENDING'));
    await settle();
    page.querySelector('button')!.click();
    const action = http.expectOne('/api/v1/orders/7/pay');
    if (conflict) {
      action.flush({}, { status: 409, statusText: 'Conflict' });
    }
    const late = conflict ? http.expectOne('/api/v1/orders/7') : action;

    await harness.navigateByUrl('/orders/8');
    http.expectOne('/api/v1/orders/8').flush({ ...order('PENDING'), id: 8 });
    late.flush(order('PAID'));
    await settle();
    expect(page.textContent).toContain('Pedido #8');
    expect(buttons(page)).toContain('Pagar (simulado)');
    expect(page.querySelector('button')!.disabled).toBe(false);
  });

  it('la recarga tras crear una categoría prevalece sobre la carga inicial', async () => {
    login('ADMIN');
    const page = await open('/admin/categories');
    const initial = http.expectOne('/api/v1/categories');
    type(page, 'name', 'Ciencia');
    submit(page);
    const created = { id: 3, name: 'Ciencia' };
    http.expectOne('/api/v1/admin/categories').flush(created);
    http.expectOne('/api/v1/categories').flush([category, created]);
    initial.flush([category]);
    await settle();
    expect(page.querySelector('tbody')?.textContent).toContain('Ciencia');
  });

  it('ante una respuesta perdida del checkout remite a los pedidos', async () => {
    login('CUSTOMER');
    const page = await open('/checkout');
    http.match('/api/v1/cart').forEach((r) => r.flush(cart));
    await settle();
    type(page, 'shippingAddress', 'Calle 1');
    submit(page);
    http.expectOne('/api/v1/orders').error(new ProgressEvent('error'));
    http.expectOne('/api/v1/cart').flush({ items: [], total: 0 });
    await settle();
    expect(page.textContent).toContain('No pudimos confirmar');
    expect(page.querySelector('a[href="/orders"]')).not.toBeNull();
  });

  it('ante un ajuste de stock sin respuesta vuelve a leer el stock', async () => {
    login('ADMIN');
    const page = await open('/admin/books/3');
    http.expectOne('/api/v1/categories').flush([category]);
    http.expectOne('/api/v1/admin/books/3').flush(book);
    await settle();
    type(page, 'delta', '5');
    page.querySelectorAll('form')[1].dispatchEvent(new Event('submit'));
    http.expectOne('/api/v1/admin/books/3/stock').error(new ProgressEvent('error'));
    http.expectOne('/api/v1/admin/books/3').flush({ ...book, stock: 9 });
    await settle();
    expect(page.textContent).toContain('El stock actual es 9');
    expect(page.querySelector<HTMLInputElement>('[formcontrolname="delta"]')!.value).toBe('');
  });

  it('reintentar en la portada vuelve a pedir las novedades', async () => {
    const page = await open('/');
    const failed = { status: 500, statusText: 'Server Error' };
    http.match((r) => r.url === '/api/v1/books').forEach((r) => r.flush({}, failed));
    http.expectOne('/api/v1/categories').flush([category]);
    await settle();
    page.querySelector<HTMLButtonElement>('app-error-message button')!.click();
    const retried = http.match((r) => r.url === '/api/v1/books');
    expect(retried.map((r) => r.request.params.get('sort')).sort()).toEqual(['createdAt,desc', 'title,asc']);
  });

  it('"Ver todo el catálogo" lleva el foco al encabezado', async () => {
    const page = await open('/');
    document.body.append(page);
    [...page.querySelectorAll('button')].find((b) => b.textContent!.includes('Ver todo'))!.click();
    expect(document.activeElement?.textContent).toBe('Todo el catálogo');
    page.remove();
  });

  it.each([
    ['PENDING', ['Marcar pagado', 'Cancelar pedido']],
    ['PAID', ['Marcar enviado', 'Cancelar pedido']],
    ['SHIPPED', ['Marcar entregado']],
    ['DELIVERED', []],
    ['CANCELLED', []],
  ])('el administrador ve las transiciones válidas de %s', async (status, expected) => {
    login('ADMIN');
    const page = await open('/admin/orders/7');
    http.expectOne('/api/v1/admin/orders/7').flush(order(status));
    await settle();
    expect(buttons(page)).toEqual(expected);
  });

  it('al editar un libro no envía el stock', async () => {
    login('ADMIN');
    const page = await open('/admin/books/3');
    http.expectOne('/api/v1/categories').flush([category]);
    http.expectOne('/api/v1/admin/books/3').flush(book);
    await settle();
    expect(page.querySelector('[formcontrolname="stock"]')).toBeNull();
    submit(page);
    const request = http.expectOne('/api/v1/admin/books/3').request;
    expect(request.method).toBe('PUT');
    expect(request.body).not.toHaveProperty('stock');
    expect(request.body).toMatchObject({ categoryId: 2, enabled: true, coverUrl: null, price: 15.5 });
  });

  it('el alta de libro exige datos válidos e incluye el stock', async () => {
    login('ADMIN');
    const page = await open('/admin/books/new');
    http.expectOne('/api/v1/categories').flush([category]);
    await settle();
    type(page, 'isbn', '123');
    submit(page);
    http.expectNone('/api/v1/admin/books');
    await settle();
    expect(page.textContent).toContain('Formato no válido');
    type(page, 'isbn', '9780000000059');
    type(page, 'title', 'Nuevo');
    type(page, 'author', 'Autor');
    type(page, 'price', '12.5');
    type(page, 'stock', '5');
    const select = page.querySelector('select')!;
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    submit(page);
    expect(http.expectOne('/api/v1/admin/books').request.body).toMatchObject({ stock: 5, categoryId: 2, price: 12.5 });
  });
});
