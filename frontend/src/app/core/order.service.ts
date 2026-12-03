import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';
import { toParams } from './http-params';
import { Order, OrderStatus, OrderSummary, Page } from './models';

export interface CheckoutRequest { shippingName: string; shippingAddress: string; expectedTotal: number }

@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/orders`;
  private readonly adminUrl = `${environment.apiUrl}/admin/orders`;

  checkout(request: CheckoutRequest) {
    return this.http.post<Order>(this.url, request);
  }

  list(page: number) {
    return this.http.get<Page<OrderSummary>>(this.url, { params: toParams({ page }) });
  }

  get(id: number) {
    return this.http.get<Order>(`${this.url}/${id}`);
  }

  pay(id: number) {
    return this.http.post<Order>(`${this.url}/${id}/pay`, null);
  }

  cancel(id: number) {
    return this.http.post<Order>(`${this.url}/${id}/cancel`, null);
  }

  adminList(status: OrderStatus | null, page: number) {
    return this.http.get<Page<OrderSummary>>(this.adminUrl, { params: toParams({ status, page }) });
  }

  adminGet(id: number) {
    return this.http.get<Order>(`${this.adminUrl}/${id}`);
  }

  setStatus(id: number, status: OrderStatus) {
    return this.http.patch<Order>(`${this.adminUrl}/${id}/status`, { status });
  }
}
