import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, combineLatest, switchMap, tap, throwError } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { BookService } from '../../core/book.service';
import { cartErrorMessage } from '../../core/cart-errors';
import { CartService } from '../../core/cart.service';
import { toLoadable } from '../../core/load';
import { positiveInt } from '../../core/query-params';
import { BookCover } from '../../shared/book-cover';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-book-detail-page',
  imports: [CurrencyPipe, RouterLink, BookCover, EmptyState, ErrorMessage],
  template: `
    @let state = book();
    @if (!state || state.loading) {
      <p>Cargando…</p>
    } @else if (state.error) {
      @if (state.error.status === 404) {
        <app-empty-state message="Libro no encontrado">
          <a class="button" routerLink="/">Volver al catálogo</a>
        </app-empty-state>
      } @else {
        <app-error-message [message]="state.error.detail" [retryable]="true" (retry)="reload()" />
      }
    } @else if (state.data) {
      @let data = state.data;
      <p class="crumbs">
        <a routerLink="/">Catálogo</a> /
        <a routerLink="/" [queryParams]="{ categoryId: data.category.id }">{{ data.category.name }}</a>
      </p>
      <article class="detail">
        <div class="detail-cover tile">
          <app-book-cover [bookId]="data.id" [title]="data.title" [author]="data.author"
                          [url]="data.coverUrl" [label]="'Portada de ' + data.title" />
        </div>
        <div class="detail-title">
          <h1>{{ data.title }}</h1>
          <p class="byline">{{ data.author }}</p>
        </div>
        <aside class="buy-box" aria-label="Compra">
          <p class="price large">{{ data.price | currency }}</p>
          <p [class]="data.stock > 0 ? 'in-stock' : 'out-of-stock'">{{ data.stock > 0 ? 'Disponible: ' + data.stock : 'Agotado' }}</p>
          @if (!auth.isAdmin()) {
            @if (data.stock > 0) {
              <label>Cantidad
                <select #amount (change)="quantity.set(+amount.value)">
                  @for (n of quantities(data.stock); track n) {
                    <option [value]="n" [selected]="n === quantity()">{{ n }}</option>
                  }
                </select>
              </label>
            }
            <button type="button" class="buy" [disabled]="data.stock === 0 || adding()" (click)="add(data.id)">Agregar al carrito</button>
          }
          @if (error(); as message) {
            <app-error-message [message]="message" />
          }
          @if (added()) {
            <p class="alert success" role="status">Agregado. <a routerLink="/cart">Ver carrito</a></p>
          }
        </aside>
        <div class="detail-body">
          @if (data.description) {
            <p>{{ data.description }}</p>
          }
          <dl>
            <dt>Categoría</dt><dd>{{ data.category.name }}</dd>
            <dt>ISBN</dt><dd>{{ data.isbn }}</dd>
          </dl>
        </div>
      </article>
    }
  `,
})
export class BookDetailPage {
  protected readonly auth = inject(AuthService);
  private readonly cart = inject(CartService);
  private readonly router = inject(Router);
  private readonly bookService = inject(BookService);
  private readonly refresh = new BehaviorSubject<void>(undefined);
  protected readonly adding = signal(false);
  protected readonly quantity = signal(1);
  protected readonly added = signal(false);
  protected readonly error = signal<string | null>(null);

  private currentId: number | null = null;

  protected readonly book = toSignal(
    combineLatest([inject(ActivatedRoute).paramMap, this.refresh]).pipe(
      tap(([params]) => {
        this.currentId = positiveInt(params.get('id'));
        this.adding.set(false);
        this.added.set(false);
        this.error.set(null);
        this.quantity.set(1);
      }),
      switchMap(([params]) => {
        const id = positiveInt(params.get('id'));
        return toLoadable(id ? this.bookService.get(id) : throwError(() => new ApiError(404, 'NOT_FOUND', '')));
      }),
    ),
  );

  protected quantities(stock: number): number[] {
    return Array.from({ length: Math.min(stock, 10) }, (_, i) => i + 1);
  }

  protected reload(): void {
    this.refresh.next();
  }

  protected add(bookId: number): void {
    if (!this.auth.token()) {
      void this.router.navigate(['/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }
    this.adding.set(true);
    this.added.set(false);
    this.error.set(null);
    this.cart.add(bookId, this.quantity()).subscribe({
      next: () => {
        if (this.currentId !== bookId) {
          return;
        }
        this.adding.set(false);
        this.added.set(true);
      },
      error: (error: ApiError) => {
        if (this.currentId !== bookId) {
          return;
        }
        this.adding.set(false);
        this.error.set(cartErrorMessage(error, this.cart.cart()));
      },
    });
  }
}
