import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { BookService } from './book.service';
import { cartErrorMessage } from './cart-errors';
import { ApiError } from './api-error';
import { CartService } from './cart.service';
import { OrderService } from './order.service';
import { setup, storeSession } from './testing';

const cart = {
  items: [{ bookId: 3, title: 'Faro', unitPrice: 10, quantity: 2, subtotal: 20, stock: 5, available: true }],
  total: 20,
};

describe('servicios de la API', () => {
  beforeEach(() => sessionStorage.clear());

  it('omite los filtros vacíos del catálogo', () => {
    const http = setup();
    TestBed.inject(BookService).list({ q: '', categoryId: null, sort: 'price,desc', page: 0 }).subscribe();
    const request = http.expectOne((r) => r.url === '/api/v1/books').request;
    expect(request.params.keys().sort()).toEqual(['page', 'sort']);
  });

  it('usa las rutas del administrador', () => {
    const http = setup();
    TestBed.inject(BookService).adjustStock(4, -2).subscribe();
    const stock = http.expectOne('/api/v1/admin/books/4/stock').request;
    expect([stock.method, stock.body]).toEqual(['PATCH', { delta: -2 }]);
    TestBed.inject(OrderService).setStatus(7, 'SHIPPED').subscribe();
    expect(http.expectOne('/api/v1/admin/orders/7/status').request.body).toEqual({ status: 'SHIPPED' });
  });

  it('carga el carrito del cliente y lo vacía al cerrar sesión', () => {
    storeSession();
    const http = setup();
    const service = TestBed.inject(CartService);
    TestBed.tick();
    http.expectOne('/api/v1/cart').flush(cart);
    expect(service.itemCount()).toBe(2);
    expect(service.total()).toBe(20);
    TestBed.inject(AuthService).logout();
    TestBed.tick();
    expect(service.cart()).toBeNull();
  });

  it('ignora una respuesta del carrito que llega tras cerrar sesión', () => {
    storeSession();
    const http = setup();
    const service = TestBed.inject(CartService);
    TestBed.tick();
    const pending = http.expectOne('/api/v1/cart');
    TestBed.inject(AuthService).logout();
    TestBed.tick();
    pending.flush(cart);
    expect(service.cart()).toBeNull();
  });

  it('identifica el libro en los errores de stock', () => {
    const error = new ApiError(409, 'INSUFFICIENT_STOCK', '', [], 3, 1);
    expect(cartErrorMessage(error, cart)).toBe('No hay stock suficiente de «Faro». Máximo disponible: 1.');
  });
});
