import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { OrderService } from '../../core/order.service';
import { ErrorMessage } from '../../shared/error-message';
import { OrderInfo } from '../../shared/order-info';
import { orderDetail } from './order-actions';

@Component({
  selector: 'app-order-detail-page',
  imports: [RouterLink, ErrorMessage, OrderInfo],
  template: `
    <p><a routerLink="/orders">‹ Mis pedidos</a></p>
    @if (state.actionError(); as message) {
      <app-error-message [message]="message" />
    }
    @if (state.order(); as order) {
      <app-order-info [order]="order" />
      @if (order.status === 'PENDING') {
        <div class="actions">
          @if (state.confirmingCancel()) {
            <span>¿Cancelar este pedido?</span>
            <button type="button" class="danger" [disabled]="state.busy()" (click)="cancel(order.id)">Sí, cancelar</button>
            <button type="button" class="secondary" (click)="state.confirmingCancel.set(false)">No</button>
          } @else {
            <button type="button" class="buy" [disabled]="state.busy()" (click)="pay(order.id)">Pagar (simulado)</button>
            <button type="button" class="secondary" [disabled]="state.busy()" (click)="state.confirmingCancel.set(true)">Cancelar pedido</button>
          }
        </div>
      }
    } @else if (state.loadError(); as error) {
      <app-error-message [message]="error.detail" />
    } @else {
      <p>Cargando…</p>
    }
  `,
})
export class OrderDetailPage {
  private readonly service = inject(OrderService);
  protected readonly state = orderDetail((id) => this.service.get(id));

  protected pay(id: number): void {
    this.state.run(this.service.pay(id));
  }

  protected cancel(id: number): void {
    this.state.run(this.service.cancel(id));
  }
}
