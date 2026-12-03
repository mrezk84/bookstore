import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { cartErrorMessage } from '../../core/cart-errors';
import { CartService } from '../../core/cart.service';
import { Cart } from '../../core/models';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-cart-page',
  imports: [CurrencyPipe, RouterLink, EmptyState, ErrorMessage],
  template: `
    <h1>Carrito</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" [retryable]="!service.cart()" (retry)="load()" />
    }
    @if (service.cart(); as cart) {
      @if (cart.items.length) {
        <table class="table-stack">
          <thead><tr><th>Libro</th><th>Precio</th><th>Cantidad</th><th>Subtotal</th><th>Acciones</th></tr></thead>
          <tbody>
            @for (item of cart.items; track item.bookId) {
              <tr>
                <td data-label="Libro">
                  <span>{{ item.title }}
                    @if (!item.available) {
                      <span class="field-error">{{ item.stock > 0 ? 'No disponible en esa cantidad (stock: ' + item.stock + ')' : 'No disponible' }}</span>
                    }
                  </span>
                </td>
                <td data-label="Precio">{{ item.unitPrice | currency }}</td>
                <td data-label="Cantidad">
                  <span class="actions">
                    <button type="button" class="secondary" [attr.aria-label]="'Quitar una unidad de ' + item.title"
                            [disabled]="busy() || item.quantity <= 1" (click)="setQuantity(item.bookId, item.quantity - 1)">−</button>
                    {{ item.quantity }}
                    <button type="button" class="secondary" [attr.aria-label]="'Agregar una unidad de ' + item.title"
                            [disabled]="busy() || item.quantity >= item.stock" (click)="setQuantity(item.bookId, item.quantity + 1)">+</button>
                  </span>
                </td>
                <td data-label="Subtotal">{{ item.subtotal | currency }}</td>
                <td data-label="Acciones">
                  <button type="button" class="secondary" [disabled]="busy()" (click)="remove(item.bookId)">Quitar</button>
                </td>
              </tr>
            }
          </tbody>
        </table>
        <p class="total">Total: {{ cart.total | currency }}</p>
        <p class="total">
          @if (blocked()) {
            <button type="button" disabled>Finalizar compra</button>
          } @else {
            <a class="button" routerLink="/checkout">Finalizar compra</a>
          }
        </p>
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
