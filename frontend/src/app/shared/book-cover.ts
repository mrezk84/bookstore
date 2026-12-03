import { Component, computed, input, linkedSignal } from '@angular/core';

/** Tonos oscuros: el texto blanco cumple contraste AA sobre todos. */
export const COVER_COLORS = ['#26545C', '#7A2E3A', '#223A6B', '#33533A', '#5A356C', '#8F4322', '#3B4252', '#4A3B32'];

/** Portada del libro; si no hay imagen o falla, se dibuja una. */
@Component({
  selector: 'app-book-cover',
  host: { class: 'book-cover' },
  template: `
    @if (url() && !failed()) {
      <img [src]="url()" [alt]="label()" loading="lazy" (error)="failed.set(true)" />
    } @else {
      <div class="drawn" [style.background-color]="color()" [attr.role]="label() ? 'img' : null"
           [attr.aria-label]="label() || null" [attr.aria-hidden]="label() ? null : 'true'">
        <span class="drawn-frame">
          <span class="drawn-title">{{ title() }}</span>
          <span class="drawn-author">{{ author() }}</span>
        </span>
      </div>
    }
  `,
})
export class BookCover {
  readonly bookId = input.required<number>();
  readonly title = input.required<string>();
  readonly author = input('');
  readonly url = input<string | null>(null);
  /** Texto alternativo; vacío cuando el título ya está al lado. */
  readonly label = input('');

  protected readonly failed = linkedSignal({ source: this.url, computation: () => false });
  protected readonly color = computed(() => COVER_COLORS[this.bookId() % COVER_COLORS.length]);
}
