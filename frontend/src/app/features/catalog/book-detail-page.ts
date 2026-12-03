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
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-book-detail-page',
  imports: [CurrencyPipe, RouterLink, EmptyState, ErrorMessage],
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
      <article class="detail">
        <div>
          @if (data.coverUrl) {
            <img class="cover" [src]="data.coverUrl" [alt]="'Portada de ' + data.title" />
          } @else {
            <div class="cover placeholder">Sin portada</div>
          }
        </div>
        <div>
          <h1>{{ data.title }}</h1>
          <p>{{ data.author }}</p>
          <p class="muted">{{ data.category.name }} · ISBN {{ data.isbn }}</p>
          <p>{{ data.description }}</p>
          <p><strong>{{ data.price | currency }}</strong></p>
          <p>{{ data.stock > 0 ? 'Disponible: ' + data.stock : 'Agotado' }}</p>
          @if (error(); as message) {
            <app-error-message [message]="message" />
          }
          @if (added()) {
            <p class="alert success" role="status">Agregado. <a routerLink="/cart">Ver carrito</a></p>
          }
          @if (!auth.isAdmin()) {
            <button type="button" [disabled]="data.stock === 0 || adding()" (click)="add(data.id)">Agregar al carrito</button>
          }
        </div>
      </article>
    }
  `,
})
export class BookDetailPage {
  protected readonly auth = inject(AuthService);
  private readonly cart = inject(CartService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly bookService = inject(BookService);
  private readonly refresh = new BehaviorSubject<void>(undefined);
  protected readonly adding = signal(false);
  protected readonly added = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly book = toSignal(
    combineLatest([this.route.paramMap, this.refresh]).pipe(
      tap(() => {
        this.added.set(false);
        this.error.set(null);
      }),
      switchMap(([params]) => {
        const id = positiveInt(params.get('id'));
        return toLoadable(id ? this.bookService.get(id) : throwError(() => new ApiError(404, 'NOT_FOUND', '')));
      }),
    ),
  );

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
    this.cart.add(bookId).subscribe({
      next: () => {
        this.adding.set(false);
        if (positiveInt(this.route.snapshot.paramMap.get('id')) === bookId) {
          this.added.set(true);
        }
      },
      error: (error: ApiError) => {
        this.adding.set(false);
        if (positiveInt(this.route.snapshot.paramMap.get('id')) === bookId) {
          this.error.set(cartErrorMessage(error, this.cart.cart()));
        }
      },
    });
  }
}
