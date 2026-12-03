import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { Order } from '../core/models';
import { StatusBadge } from './status-badge';

@Component({
  selector: 'app-order-info',
  imports: [CurrencyPipe, DatePipe, StatusBadge],
  template: `
    <h1>Pedido #{{ order().id }} <app-status-badge [status]="order().status" /></h1>
    <p class="muted">{{ order().createdAt | date: 'medium' }}</p>
    @if (order().customerEmail) {
      <p>Cliente: {{ order().customerEmail }}</p>
    }
    <p>Envío a {{ order().shippingName }}, {{ order().shippingAddress }}</p>
    <table class="table-stack">
      <thead><tr><th>Libro</th><th>Precio</th><th>Cantidad</th><th>Subtotal</th></tr></thead>
      <tbody>
        @for (item of order().items; track item.bookId) {
          <tr>
            <td data-label="Libro">{{ item.title }}</td>
            <td data-label="Precio">{{ item.unitPrice | currency }}</td>
            <td data-label="Cantidad">{{ item.quantity }}</td>
            <td data-label="Subtotal">{{ item.subtotal | currency }}</td>
          </tr>
        }
      </tbody>
    </table>
    <p class="total">Total: {{ order().total | currency }}</p>
  `,
})
export class OrderInfo {
  readonly order = input.required<Order>();
}
