import { Component, computed, input, output } from '@angular/core';

@Component({
  selector: 'app-pagination',
  template: `
    @if (totalPages() > 1) {
      <nav class="pagination" aria-label="Paginación">
        <button type="button" class="secondary" aria-label="Página anterior" [disabled]="page() === 0"
                (click)="pageChange.emit(page() - 1)">‹</button>
        @for (n of pages(); track n) {
          <button type="button" [class.secondary]="n !== page()" [attr.aria-current]="n === page() ? 'page' : null"
                  (click)="pageChange.emit(n)">{{ n + 1 }}</button>
        }
        <button type="button" class="secondary" aria-label="Página siguiente" [disabled]="page() >= totalPages() - 1"
                (click)="pageChange.emit(page() + 1)">›</button>
      </nav>
    }
  `,
})
export class Pagination {
  /** Base 0, como en la API. */
  readonly page = input.required<number>();
  readonly totalPages = input.required<number>();
  readonly pageChange = output<number>();

  protected readonly pages = computed(() => {
    const total = this.totalPages();
    const start = Math.max(0, Math.min(this.page() - 2, total - 5));
    return Array.from({ length: Math.min(5, total) }, (_, i) => start + i);
  });
}
