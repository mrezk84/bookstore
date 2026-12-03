import { CurrencyPipe } from '@angular/common';
import { Component, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ApiError } from '../core/api-error';
import { AuthService } from '../core/auth.service';
import { cartErrorMessage } from '../core/cart-errors';
import { CartService } from '../core/cart.service';
import { BookSummary } from '../core/models';
import { BookCover } from './book-cover';

@Component({
  selector: 'app-book-card',
  imports: [RouterLink, CurrencyPipe, BookCover],
  host: { class: 'book-card' },
  template: `
    <a class="tile" [routerLink]="['/books', book().id]" tabindex="-1" aria-hidden="true">
      <app-book-cover [bookId]="book().id" [title]="book().title" [author]="book().author" [url]="book().coverUrl" />
    </a>
    <a class="book-title" [routerLink]="['/books', book().id]">{{ book().title }}</a>
    <span class="muted">{{ book().author }}</span>
    <div class="card-foot">
      <span class="price">{{ book().price | currency }}</span>
      @if (!book().available) {
        <span class="out-of-stock">Agotado</span>
      } @else if (auth.isAdmin()) {
        <span class="in-stock">Disponible</span>
      } @else {
        <button type="button" class="buy" [disabled]="adding()"
                [attr.aria-label]="'Agregar al carrito: ' + book().title" (click)="add()">Agregar</button>
      }
    </div>
    <span role="status" [class.field-error]="failed()">{{ message() }}</span>
  `,
})
export class BookCard {
  readonly book = input.required<BookSummary>();
  protected readonly auth = inject(AuthService);
  private readonly cart = inject(CartService);
  private readonly router = inject(Router);
  protected readonly adding = signal(false);
  protected readonly failed = signal(false);
  protected readonly message = signal('');

  protected add(): void {
    if (!this.auth.token()) {
      void this.router.navigate(['/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }
    this.adding.set(true);
    this.message.set('');
    this.cart.add(this.book().id).subscribe({
      next: () => this.finish('Agregado al carrito', false),
      error: (error: ApiError) => this.finish(cartErrorMessage(error, this.cart.cart()), true),
    });
  }

  private finish(message: string, failed: boolean): void {
    this.adding.set(false);
    this.failed.set(failed);
    this.message.set(message);
  }
}
