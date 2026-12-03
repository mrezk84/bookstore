import { CurrencyPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BookSummary } from '../core/models';

@Component({
  selector: 'app-book-card',
  imports: [RouterLink, CurrencyPipe],
  template: `
    <a class="book-card" [routerLink]="['/books', book().id]">
      @if (book().coverUrl; as cover) {
        <img class="cover" [src]="cover" alt="" loading="lazy" />
      } @else {
        <span class="cover placeholder" aria-hidden="true">Sin portada</span>
      }
      <strong>{{ book().title }}</strong>
      <span class="muted">{{ book().author }}</span>
      <span>{{ book().price | currency }}</span>
      @if (!book().available) {
        <span class="badge" data-status="CANCELLED">Agotado</span>
      } @else {
        <span class="muted">Disponible</span>
      }
    </a>
  `,
})
export class BookCard {
  readonly book = input.required<BookSummary>();
}
