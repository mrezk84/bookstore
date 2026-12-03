import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, of, tap } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { BookService } from '../../core/book.service';
import { CategoryService } from '../../core/category.service';
import { applyServerErrors, errorText, integer, notBlank, twoDecimals } from '../../core/forms';
import { toLoadable } from '../../core/load';
import { Book, BookRequest } from '../../core/models';
import { positiveInt } from '../../core/query-params';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-admin-book-form-page',
  imports: [ReactiveFormsModule, RouterLink, ErrorMessage],
  template: `
    <p><a routerLink="/admin/books">‹ Libros</a></p>
    <h1>{{ id ? 'Editar libro' : 'Nuevo libro' }}</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" />
    }
    @if (success(); as message) {
      <p class="alert success" role="status">{{ message }}</p>
    }
    @let state = initial();
    @if (!state || state.loading) {
      <p>Cargando…</p>
    } @else if (state.error) {
      <app-error-message [message]="state.error.detail" />
    } @else if (state.data) {
      <form class="form panel" [formGroup]="form" (ngSubmit)="save()" novalidate>
        <label>ISBN (13 dígitos)
          <input formControlName="isbn" inputmode="numeric" />
          <span class="field-error">{{ errorText(form.controls.isbn) }}</span>
        </label>
        <label>Título
          <input formControlName="title" />
          <span class="field-error">{{ errorText(form.controls.title) }}</span>
        </label>
        <label>Autor
          <input formControlName="author" />
          <span class="field-error">{{ errorText(form.controls.author) }}</span>
        </label>
        <label>Descripción
          <textarea formControlName="description" rows="4"></textarea>
          <span class="field-error">{{ errorText(form.controls.description) }}</span>
        </label>
        <label>Precio
          <input type="number" step="0.01" min="0.01" formControlName="price" />
          <span class="field-error">{{ errorText(form.controls.price) }}</span>
        </label>
        @if (!id) {
          <label>Stock inicial
            <input type="number" step="1" min="0" formControlName="stock" />
            <span class="field-error">{{ errorText(form.controls.stock) }}</span>
          </label>
        }
        <label>Portada (URL)
          <input type="url" formControlName="coverUrl" />
          <span class="field-error">{{ errorText(form.controls.coverUrl) }}</span>
        </label>
        <label>Categoría
          <select formControlName="categoryId">
            <option [ngValue]="null">Elige una categoría</option>
            @for (c of state.data.categories; track c.id) {
              <option [ngValue]="c.id">{{ c.name }}</option>
            }
          </select>
          <span class="field-error">{{ errorText(form.controls.categoryId) }}</span>
        </label>
        @if (id) {
          <label class="actions"><span><input type="checkbox" formControlName="enabled" /></span> Habilitado</label>
        }
        <button type="submit" [disabled]="pending()">Guardar</button>
      </form>

      @if (id) {
        <section>
          <h2>Stock</h2>
          <p>Stock actual: {{ stock() }}</p>
          <form class="form" [formGroup]="stockForm" (ngSubmit)="adjustStock()" novalidate>
            <label>Ajuste (por ejemplo, 5 o -2)
              <input type="number" step="1" formControlName="delta" />
              <span class="field-error">{{ errorText(stockForm.controls.delta) }}</span>
            </label>
            <button type="submit" class="secondary" [disabled]="pending()">Ajustar stock</button>
          </form>
        </section>
      }
    }
  `,
})
export class AdminBookFormPage {
  private readonly service = inject(BookService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(FormBuilder);
  protected readonly id = positiveInt(inject(ActivatedRoute).snapshot.paramMap.get('id'));
  protected readonly errorText = errorText;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly success = signal<string | null>(null);
  protected readonly stock = signal(0);

  protected readonly form = this.fb.group({
    isbn: ['', [Validators.required, Validators.pattern(/^[0-9]{13}$/)]],
    title: ['', [Validators.required, notBlank, Validators.maxLength(200)]],
    author: ['', [Validators.required, notBlank, Validators.maxLength(150)]],
    description: ['', [Validators.maxLength(5000)]],
    price: [null as number | null, [Validators.required, Validators.min(0.01), twoDecimals]],
    stock: [0 as number | null, [Validators.required, Validators.min(0), Validators.max(1_000_000), integer]],
    coverUrl: ['', [Validators.maxLength(500), Validators.pattern(/^https?:\/\/\S+$/)]],
    categoryId: [null as number | null, [Validators.required]],
    enabled: [true],
  });
  protected readonly stockForm = this.fb.group({
    delta: [null as number | null, [Validators.required, integer]],
  });

  protected readonly initial = toSignal(
    toLoadable(
      forkJoin({
        categories: inject(CategoryService).list(),
        book: this.id ? this.service.adminGet(this.id).pipe(tap((book) => this.fill(book))) : of(null),
      }),
    ),
  );

  constructor() {
    if (this.id) {
      this.form.controls.stock.disable();
    }
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.pending()) {
      return;
    }
    this.start();
    const request = this.toRequest();
    const call = this.id ? this.service.update(this.id, request) : this.service.create(request);
    call.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => void this.router.navigateByUrl('/admin/books'),
      error: (error: ApiError) => {
        this.pending.set(false);
        if (error.code === 'ISBN_TAKEN') {
          this.form.controls.isbn.setErrors({ server: error.detail });
          this.error.set(error.detail);
        } else {
          this.error.set(applyServerErrors(this.form, error));
        }
      },
    });
  }

  protected adjustStock(): void {
    this.stockForm.markAllAsTouched();
    const delta = this.stockForm.value.delta;
    if (!this.id || this.stockForm.invalid || this.pending() || delta === null || delta === undefined) {
      return;
    }
    this.start();
    this.service.adjustStock(this.id, delta).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (book) => {
        this.pending.set(false);
        this.stock.set(book.stock);
        this.stockForm.reset();
        this.success.set('Stock actualizado');
      },
      error: (error: ApiError) => {
        if (error.outcomeUnknown) {
          this.reconcileStock(this.id!);
          return;
        }
        this.pending.set(false);
        this.error.set(applyServerErrors(this.stockForm, error));
      },
    });
  }

  /** El ajuste es relativo: antes de repetirlo hay que ver el stock real. */
  private reconcileStock(id: number): void {
    this.stockForm.reset();
    this.service.adminGet(id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (book) => {
        this.pending.set(false);
        this.stock.set(book.stock);
        this.error.set(`No sabemos si el ajuste se aplicó. El stock actual es ${book.stock}: revísalo antes de repetirlo.`);
      },
      error: () => {
        this.pending.set(false);
        this.error.set('No sabemos si el ajuste se aplicó. Recarga la página y revisa el stock antes de repetirlo.');
      },
    });
  }

  private start(): void {
    this.pending.set(true);
    this.error.set(null);
    this.success.set(null);
  }

  private fill(book: Book): void {
    this.stock.set(book.stock);
    this.form.patchValue({
      ...book,
      description: book.description ?? '',
      coverUrl: book.coverUrl ?? '',
      categoryId: book.category.id,
      stock: null,
    });
  }

  private toRequest(): BookRequest {
    const value = this.form.getRawValue();
    return {
      isbn: value.isbn!,
      title: value.title!.trim(),
      author: value.author!.trim(),
      description: value.description?.trim() || null,
      price: value.price!,
      coverUrl: value.coverUrl || null,
      categoryId: value.categoryId!,
      // El stock solo se envía al crear; al editar se ajusta aparte
      ...(this.id ? { enabled: value.enabled! } : { stock: value.stock! }),
    };
  }
}
