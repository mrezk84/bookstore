import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, combineLatest, map, switchMap } from 'rxjs';
import { toLoadable } from '../../core/load';
import { ORDER_STATUS_LABELS, OrderStatus } from '../../core/models';
import { OrderService } from '../../core/order.service';
import { pageParam } from '../../core/query-params';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';
import { Pagination } from '../../shared/pagination';
import { StatusBadge } from '../../shared/status-badge';

const STATUSES = Object.keys(ORDER_STATUS_LABELS) as OrderStatus[];

@Component({
  selector: 'app-admin-order-list-page',
  imports: [CurrencyPipe, DatePipe, RouterLink, EmptyState, ErrorMessage, Pagination, StatusBadge],
  template: `
    <h1>Pedidos</h1>
    <div class="toolbar">
      <label>Estado
        <select #status (change)="navigate({ status: status.value || null, page: null })">
          <option value="">Todos</option>
          @for (value of statuses; track value) {
            <option [value]="value" [selected]="value === filters().status">{{ labels[value] }}</option>
          }
        </select>
      </label>
    </div>
    @let state = orders();
    @if (!state || state.loading) {
      <p>Cargando…</p>
    } @else if (state.error) {
      <app-error-message [message]="state.error.detail" [retryable]="true" (retry)="reload()" />
    } @else if (state.data) {
      @if (state.data.content.length) {
        <table class="table-stack compact">
          <thead><tr><th>Pedido</th><th>Cliente</th><th>Fecha</th><th>Estado</th><th>Total</th></tr></thead>
          <tbody>
            @for (order of state.data.content; track order.id) {
              <tr>
                <td data-label="Pedido"><a [routerLink]="['/admin/orders', order.id]">#{{ order.id }}</a></td>
                <td data-label="Cliente">{{ order.customerEmail }}</td>
                <td data-label="Fecha">{{ order.createdAt | date: 'medium' }}</td>
                <td data-label="Estado"><app-status-badge [status]="order.status" /></td>
                <td data-label="Total">{{ order.total | currency }}</td>
              </tr>
            }
          </tbody>
        </table>
        <app-pagination [page]="state.data.page" [totalPages]="state.data.totalPages"
                        (pageChange)="navigate({ page: $event || null })" />
      } @else {
        <app-empty-state message="No hay pedidos" />
      }
    }
  `,
})
export class AdminOrderListPage {
  private readonly service = inject(OrderService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly refresh = new BehaviorSubject<void>(undefined);
  protected readonly statuses = STATUSES;
  protected readonly labels = ORDER_STATUS_LABELS;

  private readonly filters$ = this.route.queryParamMap.pipe(
    map((params) => ({
      status: STATUSES.find((s) => s === params.get('status')) ?? null,
      page: pageParam(params.get('page')),
    })),
  );
  protected readonly filters = toSignal(this.filters$, { requireSync: true });
  protected readonly orders = toSignal(
    combineLatest([this.filters$, this.refresh]).pipe(
      switchMap(([f]) => toLoadable(this.service.adminList(f.status, f.page))),
    ),
  );

  protected navigate(queryParams: Record<string, string | number | null>): void {
    void this.router.navigate([], { relativeTo: this.route, queryParams, queryParamsHandling: 'merge' });
  }

  protected reload(): void {
    this.refresh.next();
  }
}
