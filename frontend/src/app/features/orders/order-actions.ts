import { DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { Observable, map, switchMap, tap, throwError } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { toLoadable } from '../../core/load';
import { Order } from '../../core/models';
import { positiveInt } from '../../core/query-params';

/**
 * Estado común del detalle de pedido (cliente y administrador).
 * Debe llamarse en un contexto de inyección.
 */
export function orderDetail(fetch: (id: number) => Observable<Order>) {
  const destroyRef = inject(DestroyRef);
  const order = signal<Order | null>(null);
  const loadError = signal<ApiError | null>(null);
  const actionError = signal<string | null>(null);
  const busy = signal(false);
  const confirmingCancel = signal(false);
  let id: number | null = null;

  const request = () =>
    id ? fetch(id) : throwError(() => new ApiError(404, 'NOT_FOUND', 'Pedido no encontrado'));

  inject(ActivatedRoute)
    .paramMap.pipe(
      map((params) => positiveInt(params.get('id'))),
      tap((value) => {
        id = value;
        actionError.set(null);
        confirmingCancel.set(false);
      }),
      switchMap(() => toLoadable(request())),
      takeUntilDestroyed(),
    )
    .subscribe((state) => {
      order.set(state.data ?? null);
      loadError.set(state.error ?? null);
    });

  function run(action: Observable<Order>): void {
    if (busy()) {
      return;
    }
    busy.set(true);
    actionError.set(null);
    const actionId = id;
    const show = (updated: Order) => {
      if (updated.id === id) {
        order.set(updated);
      }
    };
    action.pipe(takeUntilDestroyed(destroyRef)).subscribe({
      next: (updated) => {
        show(updated);
        busy.set(false);
        if (updated.id === id) {
          confirmingCancel.set(false);
        }
      },
      error: (error: ApiError) => {
        if (id !== actionId) {
          busy.set(false);
          return;
        }
        actionError.set(error.detail);
        confirmingCancel.set(false);
        if (error.status !== 409) {
          busy.set(false);
          return;
        }
        // El estado cambió en el servidor: se recarga
        request().pipe(takeUntilDestroyed(destroyRef)).subscribe({
          next: (updated) => {
            show(updated);
            busy.set(false);
          },
          error: () => busy.set(false),
        });
      },
    });
  }

  return { order, loadError, actionError, busy, confirmingCancel, run };
}
