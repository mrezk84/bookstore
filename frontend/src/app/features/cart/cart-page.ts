import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { cartErrorMessage } from '../../core/cart-errors';
import { CartService } from '../../core/cart.service';
import { Cart } from '../../core/models';
import { BookCover } from '../../shared/book-cover';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-cart-page',
  imports: [CurrencyPipe, RouterLink, BookCover, EmptyState, ErrorMessage],
  template: `
    <h1>Tu carrito</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" [retryable]="!service.cart()" (retry)="load()" />
    }
    @if (service.cart(); as cart) {
      @if (cart.items.length) {
        <div class="with-summary">
          <ul class="panel lines">
            @for (item of cart.items; track item.bookId) {
              <li>
                <app-book-cover [bookId]="item.bookId" [title]="item.title" />
                <div>
                  <a class="book-title" [routerLink]="['/books', item.bookId]">{{ item.title }}</a>
                  <div class="muted">{{ item.unitPrice | currency }} cada uno</div>
                  @if (!item.available) {
                    <div class="field-error">{{ item.stock > 0 ? 'No disponible en esa cantidad (stock: ' + item.stock + ')' : 'No disponible' }}</div>
                  }
                  <div class="actions">
                    <button type="button" class="secondary round" [attr.aria-label]="'Quitar una unidad de ' + item.title"
                            [disabled]="busy() || item.quantity <= 1" (click)="setQuantity(item.bookId, item.quantity - 1)">−</button>
                    <span>{{ item.quantity }}</span>
                    <button type="button" class="secondary round" [attr.aria-label]="'Agregar una unidad de ' + item.title"
                            [disabled]="busy() || item.quantity >= item.stock" (click)="setQuantity(item.bookId, item.quantity + 1)">+</button>
                    <button type="button" class="link" [disabled]="busy()" (click)="remove(item.bookId)">Quitar</button>
                  </div>
                </div>
                <strong>{{ item.subtotal | currency }}</strong>
              </li>
            }
          </ul>
          <aside class="panel summary" aria-label="Resumen">
            <p class="summary-total"><span>Total</span> <strong>{{ cart.total | currency }}</strong></p>
            @if (blocked()) {
              <button type="button" class="buy" disabled>Finalizar compra</button>
            } @else {
              <a class="button buy" routerLink="/checkout">Finalizar compra</a>
            }
            <a class="keep-looking" routerLink="/">Seguir mirando libros</a>
          </aside>
        </div>
      } @else {
        <app-empty-state message="Tu carrito está vacío">
          <a class="button" routerLink="/">Ver catálogo</a>
        </app-empty-state>
      }
    } @else if (!error()) {
      <p>Cargando…</p>
    }
  `,
})
export class CartPage {
  protected readonly service = inject(CartService);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected blocked(): boolean {
    return this.busy() || !!this.service.cart()?.items.some((item) => !item.available);
  }

  protected load(): void {
    this.run(this.service.load());
  }

  protected setQuantity(bookId: number, quantity: number): void {
    this.run(this.service.setQuantity(bookId, quantity));
  }

  protected remove(bookId: number): void {
    this.run(this.service.remove(bookId));
  }

  private run(request: Observable<Cart>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: () => this.busy.set(false),
      error: (error: ApiError) => {
        this.busy.set(false);
        this.error.set(cartErrorMessage(error, this.service.cart()));
      },
    });
  }
}
