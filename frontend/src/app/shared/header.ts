import { Component, inject } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { NavigationEnd, NavigationStart, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter, map, startWith, switchMap, takeUntil, timer } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { CartService } from '../core/cart.service';

@Component({
  selector: 'app-header',
  imports: [RouterLink, RouterLinkActive, ReactiveFormsModule],
  template: `
    <header class="header">
      <a class="brand" routerLink="/">Librería</a>
      @if (!url().startsWith('/admin')) {
        <input type="search" class="search" [formControl]="search" maxlength="100"
               placeholder="Buscar…" aria-label="Buscar por título, autor o ISBN" />
      }
      <nav aria-label="Principal">
        @if (auth.isAdmin()) {
          <a routerLink="/admin/books" routerLinkActive="active">Libros</a>
          <a routerLink="/admin/categories" routerLinkActive="active">Categorías</a>
          <a routerLink="/admin/orders" routerLinkActive="active">Pedidos</a>
        }
        @if (auth.isCustomer()) {
          <a routerLink="/cart" routerLinkActive="active">Carrito ({{ cart.itemCount() }})</a>
          <a routerLink="/orders" routerLinkActive="active">Mis pedidos</a>
        }
        @if (auth.currentUser(); as user) {
          <span class="muted">{{ user.fullName }}</span>
          <button type="button" class="secondary" (click)="logout()">Salir</button>
        } @else {
          <a routerLink="/login" routerLinkActive="active">Entrar</a>
          <a routerLink="/register" routerLinkActive="active">Registrarse</a>
        }
      </nav>
    </header>
  `,
})
export class Header {
  protected readonly auth = inject(AuthService);
  protected readonly cart = inject(CartService);
  private readonly router = inject(Router);
  protected readonly search = new FormControl('', { nonNullable: true });

  private readonly navigationEnd$ = this.router.events.pipe(filter((e) => e instanceof NavigationEnd));
  protected readonly url = toSignal(
    this.navigationEnd$.pipe(map(() => this.router.url), startWith(this.router.url)),
    { requireSync: true },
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

  private urlQuery(): string {
    return this.router.parseUrl(this.router.url).queryParams['q'] ?? '';
  }

  private apply(q: string): void {
    if (q === this.urlQuery()) {
      return;
    }
    const onCatalog = this.router.url.split('?')[0] === '/';
    void this.router.navigate(['/'], {
      queryParams: { q: q || null, page: null },
      queryParamsHandling: onCatalog ? 'merge' : '',
    });
  }
}
