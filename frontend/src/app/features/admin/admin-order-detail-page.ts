import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { OrderStatus } from '../../core/models';
import { OrderService } from '../../core/order.service';
import { ErrorMessage } from '../../shared/error-message';
import { OrderInfo } from '../../shared/order-info';
import { orderDetail } from '../orders/order-actions';

/** Transiciones del ciclo de vida del pedido. */
export const TRANSITIONS: Record<OrderStatus, OrderStatus[]> = {
  PENDING: ['PAID', 'CANCELLED'],
  PAID: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
};

const ACTION_LABELS: Record<OrderStatus, string> = {
  PENDING: 'Marcar pendiente',
  PAID: 'Marcar pagado',
  SHIPPED: 'Marcar enviado',
  DELIVERED: 'Marcar entregado',
  CANCELLED: 'Cancelar pedido',
};

@Component({
  selector: 'app-admin-order-detail-page',
  imports: [RouterLink, ErrorMessage, OrderInfo],
  template: `
    <p><a routerLink="/admin/orders">‹ Pedidos</a></p>
    @if (state.actionError(); as message) {
      <app-error-message [message]="message" />
    }
    @if (state.order(); as order) {
      <app-order-info [order]="order" />
      <div class="actions">
        @if (state.confirmingCancel()) {
          <span>¿Cancelar este pedido? Se repondrá el stock.</span>
          <button type="button" class="danger" [disabled]="state.busy()" (click)="setStatus(order.id, 'CANCELLED')">Sí, cancelar</button>
          <button type="button" class="secondary" (click)="state.confirmingCancel.set(false)">No</button>
        } @else {
          @for (next of transitions[order.status]; track next) {
            <button type="button" [class.secondary]="next === 'CANCELLED'" [disabled]="state.busy()"
                    (click)="next === 'CANCELLED' ? state.confirmingCancel.set(true) : setStatus(order.id, next)">{{ labels[next] }}</button>
          }
        }
      </div>
    } @else if (state.loadError(); as error) {
      <app-error-message [message]="error.detail" />
    } @else {
      <p>Cargando…</p>
    }
  `,
})
export class AdminOrderDetailPage {
  private readonly service = inject(OrderService);
  protected readonly transitions = TRANSITIONS;
  protected readonly labels = ACTION_LABELS;
  protected readonly state = orderDetail((id) => this.service.adminGet(id));

  protected setStatus(id: number, status: OrderStatus): void {
    this.state.run(this.service.setStatus(id, status));
  }
}
