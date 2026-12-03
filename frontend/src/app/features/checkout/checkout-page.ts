import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { cartErrorMessage } from '../../core/cart-errors';
import { CartService } from '../../core/cart.service';
import { applyServerErrors, errorText, notBlank } from '../../core/forms';
import { OrderService } from '../../core/order.service';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-checkout-page',
  imports: [CurrencyPipe, ReactiveFormsModule, RouterLink, EmptyState, ErrorMessage],
  template: `
    <h1>Finalizar compra</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" [retryable]="loadFailed() || !cart.cart()" (retry)="load()" />
    }
    @if (unconfirmed()) {
      <p><a routerLink="/orders">Ver mis pedidos</a></p>
    }
    @if (cart.cart(); as data) {
      @if (data.items.length) {
        <form class="with-summary" [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="panel form">
            <h2>Datos de envío</h2>
          <label>Nombre
            <input formControlName="shippingName" autocomplete="name" />
            <span class="field-error">{{ errorText(form.controls.shippingName) }}</span>
          </label>
          <label>Dirección
            <textarea formControlName="shippingAddress" autocomplete="street-address" rows="3"></textarea>
            <span class="field-error">{{ errorText(form.controls.shippingAddress) }}</span>
          </label>
            <a routerLink="/cart">Volver al carrito</a>
          </div>
          <aside class="panel summary">
            <h2>Resumen</h2>
            <ul>
              @for (item of data.items; track item.bookId) {
                <li>{{ item.quantity }} × {{ item.title }}: {{ item.subtotal | currency }}</li>
              }
            </ul>
            <p class="price">Total: {{ data.total | currency }}</p>
            <button type="submit" class="buy" [disabled]="pending()">Confirmar pedido</button>
          </aside>
        </form>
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
export class CheckoutPage {
  protected readonly cart = inject(CartService);
  private readonly orders = inject(OrderService);
  private readonly router = inject(Router);
  protected readonly errorText = errorText;
  protected readonly pending = signal(false);
  protected readonly loadFailed = signal(false);
  /** El envío no tuvo respuesta: el pedido puede haberse creado. */
  protected readonly unconfirmed = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    shippingName: [inject(AuthService).currentUser()?.fullName ?? '', [Validators.required, notBlank, Validators.maxLength(100)]],
    shippingAddress: ['', [Validators.required, notBlank, Validators.maxLength(300)]],
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set(null);
    this.loadFailed.set(false);
    this.pending.set(true);
    this.cart.load().subscribe({
      next: () => this.pending.set(false),
      error: (error: ApiError) => {
        this.error.set(error.detail);
        this.loadFailed.set(true);
        this.pending.set(false);
      },
    });
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    const cart = this.cart.cart();
    if (this.form.invalid || this.pending() || !cart) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    this.loadFailed.set(false);
    this.unconfirmed.set(false);
    this.orders.checkout({ ...this.form.getRawValue(), expectedTotal: cart.total }).subscribe({
      next: (order) => {
        // El botón sigue bloqueado hasta salir de la página: evita un segundo envío
        this.cart.load().subscribe({ error: () => undefined });
        void this.router.navigate(['/orders', order.id]);
      },
      error: (error: ApiError) => {
        if (error.code === 'EMPTY_CART') {
          void this.router.navigateByUrl('/cart');
          return;
        }
        const unknown = error.outcomeUnknown;
        this.unconfirmed.set(unknown);
        this.error.set(
          unknown
            ? 'No pudimos confirmar si el pedido se creó. Revisa tus pedidos antes de intentarlo de nuevo.'
            : error.errors.length ? applyServerErrors(this.form, error) : cartErrorMessage(error, cart),
        );
        if (unknown || error.status === 409) {
          // Se muestra el carrito actualizado antes de permitir otro intento
          this.cart.load().subscribe({
            next: () => this.pending.set(false),
            error: () => this.pending.set(false),
          });
        } else {
          this.pending.set(false);
        }
      },
    });
  }
}
