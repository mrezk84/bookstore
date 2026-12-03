import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { setup, storeSession } from '../core/testing';
import { BookCard } from './book-card';
import { BookCover, COVER_COLORS } from './book-cover';
import { CategoryShelf } from './category-shelf';
import { Header } from './header';

const book = {
  id: 3, title: 'Faro', author: 'Autora', price: 15.5, coverUrl: null, available: true,
  category: { id: 2, name: 'Novela' },
};

describe('rediseño', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
  });

  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
  });

  async function card(available = true) {
    const fixture = TestBed.createComponent(BookCard);
    fixture.componentRef.setInput('book', { ...book, available });
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('dibuja la portada sin URL o con imagen rota, con color estable', async () => {
    setup();
    const fixture = TestBed.createComponent(BookCover);
    fixture.componentRef.setInput('bookId', 3);
    fixture.componentRef.setInput('title', 'Faro');
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.drawn')?.textContent).toContain('Faro');
    const color = root.querySelector<HTMLElement>('.drawn')!.style.backgroundColor;

    fixture.componentRef.setInput('url', 'https://example.com/rota.jpg');
    await fixture.whenStable();
    root.querySelector('img')!.dispatchEvent(new Event('error'));
    await fixture.whenStable();
    expect(root.querySelector('img')).toBeNull();
    expect(root.querySelector<HTMLElement>('.drawn')!.style.backgroundColor).toBe(color);
    expect(COVER_COLORS.length).toBeGreaterThan(3);
  });

  it('la ficha lleva al visitante al login', async () => {
    setup();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    (await card()).querySelector('button')!.click();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/' } });
  });

  it('la ficha no ofrece comprar al administrador ni un libro agotado', async () => {
    storeSession('ADMIN');
    setup();
    expect((await card()).querySelector('button')).toBeNull();
    TestBed.resetTestingModule();
    sessionStorage.clear();
    setup();
    const soldOut = await card(false);
    expect(soldOut.querySelector('button')).toBeNull();
    expect(soldOut.textContent).toContain('Agotado');
  });

  it('la búsqueda de la cabecera conserva la categoría', async () => {
    http = setup([{ path: '**', children: [] }]);
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/?categoryId=2');
    const fixture = TestBed.createComponent(Header);
    await fixture.whenStable();
    http.expectOne('/api/v1/categories').flush([book.category]);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    root.querySelector<HTMLInputElement>('input[type=search]')!.value = 'faro';
    root.querySelector('input[type=search]')!.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    expect(router.url).toBe('/?categoryId=2&q=faro');
  });

  it('el detalle envía la cantidad elegida, limitada por el stock', async () => {
    storeSession();
    http = setup(routes);
    const harness = await RouterTestingHarness.create('/books/3');
    http.expectOne('/api/v1/books/3').flush({ ...book, isbn: '9780000000011', description: null, stock: 4, enabled: true });
    await harness.fixture.whenStable();
    const root = harness.routeNativeElement!;
    const select = root.querySelector('select')!;
    expect(select.options.length).toBe(4);
    select.value = '3';
    select.dispatchEvent(new Event('change'));
    root.querySelector<HTMLButtonElement>('button.buy')!.click();
    expect(http.expectOne('/api/v1/cart/items').request.body).toEqual({ bookId: 3, quantity: 3 });
    // Carga automática del carrito al haber un cliente con sesión
    http.match('/api/v1/cart').forEach((r) => r.flush({ items: [], total: 0 }));
  });

  it('cada lomo de la estantería lleva a su categoría', async () => {
    setup([{ path: '**', children: [] }]);
    const fixture = TestBed.createComponent(CategoryShelf);
    fixture.componentRef.setInput('categories', [book.category]);
    await fixture.whenStable();
    const link = (fixture.nativeElement as HTMLElement).querySelector('a')!;
    expect(link.getAttribute('href')).toBe('/?categoryId=2');
    expect(link.textContent).toContain('Novela');
  });
});
