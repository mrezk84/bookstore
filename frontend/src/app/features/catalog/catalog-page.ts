import { Component, ElementRef, computed, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, combineLatest, distinctUntilChanged, map, of, switchMap } from 'rxjs';
import { BookService } from '../../core/book.service';
import { CategoryService } from '../../core/category.service';
import { toLoadable } from '../../core/load';
import { pageParam, positiveInt } from '../../core/query-params';
import { BookCard } from '../../shared/book-card';
import { CategoryShelf } from '../../shared/category-shelf';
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
  imports: [RouterLink, BookCard, CategoryShelf, EmptyState, ErrorMessage, Pagination],
  template: `
    @if (isHome()) {
      <section class="hero">
        <div>
          <h1>Saca un tomo del estante.</h1>
          <p>Elige una sección por su lomo o busca por título, autor o ISBN.</p>
          <button type="button" (click)="showCatalog()">Ver todo el catálogo</button>
        </div>
        <app-category-shelf [categories]="categories()?.data ?? []" />
      </section>
      @if (news()?.data?.content; as latest) {
        @if (latest.length) {
          <section class="news">
            <h2>Novedades</h2>
            <div class="shelf">
              @for (book of latest.slice(0, 8); track book.id) {
                <app-book-card [book]="book" />
              }
            </div>
          </section>
        }
      }
    }
    <div [class.with-sidebar]="!isHome()">
      @if (!isHome()) {
        <nav class="panel sidebar" aria-label="Filtrar por categoría">
          <h2>Categorías</h2>
          @if (categories()?.error) {
            <app-error-message message="No se pudieron cargar las categorías" />
          }
          <ul>
            <li><a routerLink="/" [queryParams]="{ categoryId: null, page: null }" queryParamsHandling="merge"
                   [class.selected]="!filters().categoryId">Todas</a></li>
            @for (category of categories()?.data; track category.id) {
              <li><a routerLink="/" [queryParams]="{ categoryId: category.id, page: null }" queryParamsHandling="merge"
                     [class.selected]="filters().categoryId === category.id">{{ category.name }}</a></li>
            }
          </ul>
        </nav>
      }
      <section aria-live="polite">
        <div class="results-head">
          <div>
            @if (isHome()) {
              <h2 #catalogTitle tabindex="-1">Todo el catálogo</h2>
            } @else {
              <h1>Resultados</h1>
            }
            @if (books()?.data; as page) {
              <span class="muted">{{ page.totalElements }} {{ page.totalElements === 1 ? 'libro' : 'libros' }}</span>
            }
          </div>
          <label>Orden
            <select #sort (change)="navigate({ sort: sort.value, page: null })">
              @for (option of sorts; track option.value) {
                <option [value]="option.value" [selected]="option.value === filters().sort">{{ option.label }}</option>
              }
            </select>
          </label>
        </div>
        @if (filters().q || filters().categoryId) {
          <div class="chips">
            @if (filters().q) {
              <button type="button" class="chip" aria-label="Quitar búsqueda" (click)="navigate({ q: null, page: null })">“{{ filters().q }}” ✕</button>
            }
            @if (filters().categoryId) {
              <button type="button" class="chip" aria-label="Quitar categoría" (click)="navigate({ categoryId: null, page: null })">{{ categoryName() }} ✕</button>
            }
          </div>
        }
        @let state = books();
        @if (!state || state.loading) {
          <p class="sr-only">Cargando…</p>
          <div class="grid" aria-hidden="true">
            @for (n of [1, 2, 3, 4, 5, 6]; track n) {
              <div class="skeleton"></div>
            }
          </div>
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
  private readonly catalogTitle = viewChild<ElementRef<HTMLElement>>('catalogTitle');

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
  protected readonly categoryName = computed(
    () => this.categories()?.data?.find((c) => c.id === this.filters().categoryId)?.name ?? 'Categoría',
  );

  /** Portada de la tienda: sin búsqueda ni categoría y en la primera página. */
  protected readonly isHome = computed(() => {
    const { q, categoryId, page } = this.filters();
    return !q && !categoryId && page === 0;
  });
  protected readonly news = toSignal(
    combineLatest([
      this.filters$.pipe(
        map(({ q, categoryId, page }) => !q && !categoryId && page === 0),
        distinctUntilChanged(),
      ),
      this.refresh,
    ]).pipe(
      switchMap(([home]) => (home ? toLoadable(this.bookService.list({ sort: 'createdAt,desc' })) : of(null))),
    ),
  );

  protected showCatalog(): void {
    const title = this.catalogTitle()?.nativeElement;
    title?.focus({ preventScroll: true });
    title?.scrollIntoView?.();
  }

  protected navigate(queryParams: Record<string, string | number | null>): void {
    void this.router.navigate([], { relativeTo: this.route, queryParams, queryParamsHandling: 'merge' });
  }

  protected reload(): void {
    this.refresh.next();
  }
}
