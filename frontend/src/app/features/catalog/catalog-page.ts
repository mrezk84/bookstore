import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, combineLatest, map, switchMap } from 'rxjs';
import { BookService } from '../../core/book.service';
import { CategoryService } from '../../core/category.service';
import { toLoadable } from '../../core/load';
import { pageParam, positiveInt } from '../../core/query-params';
import { BookCard } from '../../shared/book-card';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';
import { Pagination } from '../../shared/pagination';

const SORTS = [
  { value: 'title,asc', label: 'Título' },
  { value: 'price,asc', label: 'Precio: menor a mayor' },
  { value: 'price,desc', label: 'Precio: mayor a menor' },
  { value: 'createdAt,desc', label: 'Novedades' },
];

@Component({
  selector: 'app-catalog-page',
  imports: [RouterLink, BookCard, EmptyState, ErrorMessage, Pagination],
  template: `
    <h1>Catálogo</h1>
    <div class="catalog">
      <nav aria-label="Categorías">
        <h2>Categorías</h2>
        @if (categories()?.error) {
          <app-error-message message="No se pudieron cargar las categorías" />
        }
        <ul class="categories">
          <li><a routerLink="/" [queryParams]="{ categoryId: null, page: null }" queryParamsHandling="merge"
                 [class.selected]="!filters().categoryId">Todas</a></li>
          @for (category of categories()?.data; track category.id) {
            <li><a routerLink="/" [queryParams]="{ categoryId: category.id, page: null }" queryParamsHandling="merge"
                   [class.selected]="filters().categoryId === category.id">{{ category.name }}</a></li>
          }
        </ul>
      </nav>
      <section aria-live="polite">
        <div class="toolbar">
          <label>Orden
            <select #sort (change)="navigate({ sort: sort.value, page: null })">
              @for (option of sorts; track option.value) {
                <option [value]="option.value" [selected]="option.value === filters().sort">{{ option.label }}</option>
              }
            </select>
          </label>
        </div>
        @let state = books();
        @if (!state || state.loading) {
          <p>Cargando…</p>
        } @else if (state.error) {
          <app-error-message [message]="state.error.detail" [retryable]="true" (retry)="reload()" />
        } @else if (state.data) {
          @if (state.data.content.length) {
            <div class="grid">
              @for (book of state.data.content; track book.id) {
                <app-book-card [book]="book" />
              }
            </div>
            <app-pagination [page]="state.data.page" [totalPages]="state.data.totalPages"
                            (pageChange)="navigate({ page: $event || null })" />
          } @else {
            <app-empty-state message="No hay libros que coincidan">
              <a class="button secondary" routerLink="/">Limpiar filtros</a>
            </app-empty-state>
          }
        }
      </section>
    </div>
  `,
})
export class CatalogPage {
  private readonly bookService = inject(BookService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly refresh = new BehaviorSubject<void>(undefined);
  protected readonly sorts = SORTS;

  /** Los filtros viven en la URL. */
  private readonly filters$ = this.route.queryParamMap.pipe(
    map((params) => ({
      q: (params.get('q') ?? '').slice(0, 100),
      categoryId: positiveInt(params.get('categoryId')),
      sort: SORTS.find((s) => s.value === params.get('sort'))?.value ?? SORTS[0].value,
      page: pageParam(params.get('page')),
    })),
  );
  protected readonly filters = toSignal(this.filters$, { requireSync: true });
  protected readonly books = toSignal(
    combineLatest([this.filters$, this.refresh]).pipe(
      // switchMap cancela las respuestas obsoletas
      switchMap(([filters]) => toLoadable(this.bookService.list(filters))),
    ),
  );
  protected readonly categories = toSignal(toLoadable(inject(CategoryService).list()));

  protected navigate(queryParams: Record<string, string | number | null>): void {
    void this.router.navigate([], { relativeTo: this.route, queryParams, queryParamsHandling: 'merge' });
  }

  protected reload(): void {
    this.refresh.next();
  }
}
