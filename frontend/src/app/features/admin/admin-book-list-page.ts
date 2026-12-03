import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, Observable, combineLatest, map, switchMap } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { BookService } from '../../core/book.service';
import { CategoryService } from '../../core/category.service';
import { toLoadable } from '../../core/load';
import { Book } from '../../core/models';
import { pageParam, positiveInt } from '../../core/query-params';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';
import { Pagination } from '../../shared/pagination';

@Component({
  selector: 'app-admin-book-list-page',
  imports: [CurrencyPipe, RouterLink, EmptyState, ErrorMessage, Pagination],
  template: `
    <h1>Libros</h1>
    <form class="toolbar" (submit)="$event.preventDefault(); navigate({ q: q.value.trim() || null, page: null })">
      <label>Buscar <input #q type="search" maxlength="100" [value]="filters().q" /></label>
      <label>Categoría
        <select #category (change)="navigate({ categoryId: category.value || null, page: null })">
          <option value="">Todas</option>
          @for (c of categories()?.data; track c.id) {
            <option [value]="c.id" [selected]="c.id === filters().categoryId">{{ c.name }}</option>
          }
        </select>
      </label>
      <label>Estado
        <select #enabled (change)="navigate({ enabled: enabled.value || null, page: null })">
          <option value="">Todos</option>
          <option value="true" [selected]="filters().enabled === true">Habilitados</option>
          <option value="false" [selected]="filters().enabled === false">Deshabilitados</option>
        </select>
      </label>
      <button type="submit" class="secondary">Buscar</button>
      <a class="button" routerLink="/admin/books/new">Nuevo libro</a>
    </form>
    @if (actionError(); as message) {
      <app-error-message [message]="message" />
    }
    @let state = books();
    @if (!state || state.loading) {
      <p>Cargando…</p>
    } @else if (state.error) {
      <app-error-message [message]="state.error.detail" [retryable]="true" (retry)="reload()" />
    } @else if (state.data) {
      @if (state.data.content.length) {
        <table class="table-stack compact">
          <thead><tr><th>Título</th><th>ISBN</th><th>Precio</th><th>Stock</th><th>Estado</th><th>Acciones</th></tr></thead>
          <tbody>
            @for (book of state.data.content; track book.id) {
              <tr>
                <td data-label="Título"><a [routerLink]="['/admin/books', book.id]">{{ book.title }}</a></td>
                <td data-label="ISBN">{{ book.isbn }}</td>
                <td data-label="Precio">{{ book.price | currency }}</td>
                <td data-label="Stock">{{ book.stock }}</td>
                <td data-label="Estado">{{ book.enabled ? 'Habilitado' : 'Deshabilitado' }}</td>
                <td data-label="Acciones">
                  <button type="button" class="secondary" [disabled]="busy()" (click)="toggle(book)">
                    {{ book.enabled ? 'Deshabilitar' : 'Habilitar' }}
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
        <app-pagination [page]="state.data.page" [totalPages]="state.data.totalPages"
                        (pageChange)="navigate({ page: $event || null })" />
      } @else {
        <app-empty-state message="No hay libros que coincidan">
          <a class="button secondary" routerLink="/admin/books">Limpiar filtros</a>
        </app-empty-state>
      }
    }
  `,
})
export class AdminBookListPage {
  private readonly service = inject(BookService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly refresh = new BehaviorSubject<void>(undefined);
  protected readonly busy = signal(false);
  protected readonly actionError = signal<string | null>(null);

  private readonly filters$ = this.route.queryParamMap.pipe(
    map((params) => {
      const enabled = params.get('enabled');
      return {
        q: (params.get('q') ?? '').slice(0, 100),
        categoryId: positiveInt(params.get('categoryId')),
        enabled: enabled === 'true' ? true : enabled === 'false' ? false : null,
        page: pageParam(params.get('page')),
      };
    }),
  );
  protected readonly filters = toSignal(this.filters$, { requireSync: true });
  protected readonly books = toSignal(
    combineLatest([this.filters$, this.refresh]).pipe(
      switchMap(([filters]) => toLoadable(this.service.adminList(filters))),
    ),
  );
  protected readonly categories = toSignal(toLoadable(inject(CategoryService).list()));

  protected navigate(queryParams: Record<string, string | number | null>): void {
    void this.router.navigate([], { relativeTo: this.route, queryParams, queryParamsHandling: 'merge' });
  }

  protected reload(): void {
    this.refresh.next();
  }

  protected toggle(book: Book): void {
    this.busy.set(true);
    this.actionError.set(null);
    // Habilitar exige un PUT completo: se parte de los datos actuales del servidor
    const request: Observable<unknown> = book.enabled
      ? this.service.disable(book.id)
      : this.service.adminGet(book.id).pipe(
          switchMap(({ isbn, title, author, description, price, coverUrl, category }) =>
            this.service.update(book.id, {
              isbn, title, author, description, price, coverUrl, categoryId: category.id, enabled: true,
            }),
          ),
        );
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.reload();
      },
      error: (error: ApiError) => {
        this.busy.set(false);
        this.actionError.set(error.detail);
      },
    });
  }
}
