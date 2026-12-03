import { Component, inject } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { NavigationEnd, NavigationStart, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { catchError, distinctUntilChanged, filter, map, of, startWith, switchMap, takeUntil, timer } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { CartService } from '../core/cart.service';
import { CategoryService } from '../core/category.service';
import { Category } from '../core/models';
import { positiveInt } from '../core/query-params';
import { Logo } from './logo';

@Component({
  selector: 'app-header',
  imports: [RouterLink, RouterLinkActive, ReactiveFormsModule, Logo],
  template: `
    <header class="header">
      <div class="header-main">
        <a class="brand" routerLink="/"><app-logo /></a>
        @if (!inAdmin()) {
          <form class="search" role="search" (submit)="$event.preventDefault(); apply(search.value.trim())">
            <input type="search" [formControl]="search" maxlength="100"
                   placeholder="Busca por título, autor o ISBN" aria-label="Buscar por título, autor o ISBN" />
            <button type="submit">Buscar</button>
          </form>
        }
        <nav aria-label="Principal">
          @if (auth.currentUser(); as user) {
            <span class="greeting">Hola, {{ user.fullName }}</span>
          }
          @if (auth.isAdmin()) {
            <a routerLink="/admin/books" routerLinkActive="active">Libros</a>
            <a routerLink="/admin/categories" routerLinkActive="active">Categorías</a>
            <a routerLink="/admin/orders" routerLinkActive="active">Pedidos</a>
          }
          @if (auth.isCustomer()) {
            <a routerLink="/orders" routerLinkActive="active">Mis pedidos</a>
            <a routerLink="/cart" routerLinkActive="active" class="cart-link">Carrito <span class="count">{{ cart.itemCount() }}</span></a>
          }
          @if (auth.isLoggedIn()) {
            <button type="button" class="on-dark" (click)="logout()">Salir</button>
          } @else {
            <a routerLink="/login" routerLinkActive="active">Entrar</a>
            <a routerLink="/register" routerLinkActive="active">Registrarse</a>
          }
        </nav>
      </div>
      @if (!inAdmin()) {
        <nav class="category-bar" aria-label="Explorar por categoría">
          <a routerLink="/" [class.selected]="onCatalog() && !categoryId()">Todos</a>
          @for (c of categories(); track c.id) {
            <a routerLink="/" [queryParams]="{ categoryId: c.id }" [class.selected]="c.id === categoryId()">{{ c.name }}</a>
          }
        </nav>
      }
    </header>
  `,
})
export class Header {
  protected readonly auth = inject(AuthService);
  protected readonly cart = inject(CartService);
  private readonly router = inject(Router);
  private readonly categoryService = inject(CategoryService);
  protected readonly search = new FormControl('', { nonNullable: true });

  private readonly navigationEnd$ = this.router.events.pipe(filter((e) => e instanceof NavigationEnd));
  private readonly url$ = this.navigationEnd$.pipe(map(() => this.router.url), startWith(this.router.url));
  private readonly url = toSignal(this.url$, { requireSync: true });

  protected readonly inAdmin = () => this.url().startsWith('/admin');
  protected readonly onCatalog = () => this.url().split('?')[0] === '/';
  protected readonly categoryId = () => positiveInt(this.router.parseUrl(this.url()).queryParams['categoryId']);

  /** Se vuelven a pedir al salir de la administración, donde pueden haber cambiado. */
  protected readonly categories = toSignal(
    this.url$.pipe(
      map((url) => url.startsWith('/admin')),
      distinctUntilChanged(),
      filter((admin) => !admin),
      // Sin categorías la tienda sigue funcionando
      switchMap(() => this.categoryService.list().pipe(catchError(() => of<Category[]>([])))),
    ),
    { initialValue: [] as Category[] },
  );

  constructor() {
    this.navigationEnd$.pipe(takeUntilDestroyed()).subscribe(() => {
      const q = this.urlQuery();
      if (this.search.value.trim() !== q) {
        this.search.setValue(q, { emitEvent: false });
      }
    });
    const navigationStart$ = this.router.events.pipe(filter((e) => e instanceof NavigationStart));
    this.search.valueChanges
      .pipe(
        // Si se navega a otra parte antes de que venza la espera, se descarta la búsqueda
        switchMap((value) => timer(300).pipe(map(() => value.trim()), takeUntil(navigationStart$))),
        takeUntilDestroyed(),
      )
      .subscribe((q) => this.apply(q));
  }

  protected logout(): void {
    this.auth.logout();
    void this.router.navigateByUrl('/');
  }

  /** En el catálogo conserva la categoría elegida. */
  protected apply(q: string): void {
    if (q === this.urlQuery()) {
      return;
    }
    void this.router.navigate(['/'], {
      queryParams: { q: q || null, page: null },
      queryParamsHandling: this.onCatalog() ? 'merge' : '',
    });
  }

  private urlQuery(): string {
    return this.router.parseUrl(this.router.url).queryParams['q'] ?? '';
  }
}
