import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, combineLatest, switchMap } from 'rxjs';
import { toLoadable } from '../../core/load';
import { OrderService } from '../../core/order.service';
import { pageParam } from '../../core/query-params';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';
import { Pagination } from '../../shared/pagination';
import { StatusBadge } from '../../shared/status-badge';

@Component({
  selector: 'app-order-list-page',
  imports: [CurrencyPipe, DatePipe, RouterLink, EmptyState, ErrorMessage, Pagination, StatusBadge],
  template: `
    <h1>Mis pedidos</h1>
    @let state = orders();
    @if (!state || state.loading) {
      <p>Cargando…</p>
    } @else if (state.error) {
      <app-error-message [message]="state.error.detail" [retryable]="true" (retry)="reload()" />
    } @else if (state.data) {
      @if (state.data.content.length) {
        <table class="table-stack">
          <thead><tr><th>Pedido</th><th>Fecha</th><th>Estado</th><th>Total</th></tr></thead>
          <tbody>
            @for (order of state.data.content; track order.id) {
              <tr>
                <td data-label="Pedido"><a [routerLink]="['/orders', order.id]">#{{ order.id }}</a></td>
                <td data-label="Fecha">{{ order.createdAt | date: 'medium' }}</td>
                <td data-label="Estado"><app-status-badge [status]="order.status" /></td>
                <td data-label="Total">{{ order.total | currency }}</td>
              </tr>
            }
          </tbody>
        </table>
        <app-pagination [page]="state.data.page" [totalPages]="state.data.totalPages" (pageChange)="goTo($event)" />
      } @else {
        <app-empty-state message="Todavía no tienes pedidos">
          <a class="button" routerLink="/">Ver catálogo</a>
        </app-empty-state>
      }
    }
  `,
})
export class OrderListPage {
  private readonly service = inject(OrderService);
  private readonly router = inject(Router);
  private readonly refresh = new BehaviorSubject<void>(undefined);
  protected readonly orders = toSignal(
    combineLatest([inject(ActivatedRoute).queryParamMap, this.refresh]).pipe(
      switchMap(([params]) => toLoadable(this.service.list(pageParam(params.get('page'))))),
    ),
  );

  protected goTo(page: number): void {
    void this.router.navigate(['/orders'], { queryParams: { page: page || null } });
  }

  protected reload(): void {
    this.refresh.next();
  }
}
