import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { ApiError } from '../../core/api-error';
import { CategoryService } from '../../core/category.service';
import { errorText, notBlank } from '../../core/forms';
import { Category } from '../../core/models';
import { EmptyState } from '../../shared/empty-state';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-admin-categories-page',
  imports: [ReactiveFormsModule, EmptyState, ErrorMessage],
  template: `
    <h1>Categorías</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" [retryable]="!categories()" (retry)="load()" />
    }
    <form class="toolbar" [formGroup]="createForm" (ngSubmit)="create()" novalidate>
      <label>Nueva categoría
        <input formControlName="name" />
        <span class="field-error">{{ errorText(createForm.controls.name) }}</span>
      </label>
      <button type="submit" [disabled]="busy()">Agregar</button>
    </form>
    @if (categories(); as list) {
      @if (list.length) {
        <table class="compact">
          <thead><tr><th>Nombre</th><th>Acciones</th></tr></thead>
          <tbody>
            @for (category of list; track category.id) {
              <tr>
                @if (editing() === category.id) {
                  <td colspan="2">
                    <form class="toolbar" [formGroup]="editForm" (ngSubmit)="rename(category.id)" novalidate>
                      <label>Nombre
                        <input formControlName="name" />
                        <span class="field-error">{{ errorText(editForm.controls.name) }}</span>
                      </label>
                      <button type="submit" [disabled]="busy()">Guardar</button>
                      <button type="button" class="secondary" (click)="editing.set(null)">Cancelar</button>
                    </form>
                  </td>
                } @else {
                  <td>{{ category.name }}</td>
                  <td>
                    <span class="actions">
                      @if (deleting() === category.id) {
                        <span>¿Eliminar?</span>
                        <button type="button" class="danger" [disabled]="busy()" (click)="remove(category.id)">Sí</button>
                        <button type="button" class="secondary" (click)="deleting.set(null)">No</button>
                      } @else {
                        <button type="button" class="secondary" (click)="edit(category)">Renombrar</button>
                        <button type="button" class="secondary" (click)="deleting.set(category.id)">Eliminar</button>
                      }
                    </span>
                  </td>
                }
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <app-empty-state message="No hay categorías" />
      }
    } @else if (!error()) {
      <p>Cargando…</p>
    }
  `,
})
export class AdminCategoriesPage {
  private readonly service = inject(CategoryService);
  private readonly fb = inject(FormBuilder);
  protected readonly errorText = errorText;
  protected readonly categories = signal<Category[] | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly editing = signal<number | null>(null);
  protected readonly deleting = signal<number | null>(null);
  private readonly nameRules = [Validators.required, notBlank, Validators.maxLength(50)];
  protected readonly createForm = this.fb.nonNullable.group({ name: ['', this.nameRules] });
  protected readonly editForm = this.fb.nonNullable.group({ name: ['', this.nameRules] });

  private generation = 0;

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set(null);
    const generation = ++this.generation;
    this.service.list().subscribe({
      next: (list) => {
        if (generation === this.generation) {
          this.categories.set(list);
        }
      },
      error: (error: ApiError) => {
        if (generation === this.generation) {
          this.error.set(error.detail);
        }
      },
    });
  }

  protected create(): void {
    this.createForm.markAllAsTouched();
    if (this.createForm.valid) {
      this.run(this.service.create(this.createForm.getRawValue().name.trim()), () => this.createForm.reset());
    }
  }

  protected edit(category: Category): void {
    this.editForm.reset({ name: category.name });
    this.editing.set(category.id);
  }

  protected rename(id: number): void {
    this.editForm.markAllAsTouched();
    if (this.editForm.valid) {
      this.run(this.service.rename(id, this.editForm.getRawValue().name.trim()), () => this.editing.set(null));
    }
  }

  protected remove(id: number): void {
    this.run(this.service.remove(id), () => undefined);
  }

  private run(request: Observable<unknown>, done: () => void): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.deleting.set(null);
        done();
        this.load();
      },
      error: (error: ApiError) => {
        this.busy.set(false);
        this.deleting.set(null);
        this.error.set(messageFor(error));
      },
    });
  }
}

function messageFor(error: ApiError): string {
  switch (error.code) {
    case 'CATEGORY_NAME_TAKEN':
      return 'Ya existe una categoría con ese nombre';
    case 'CATEGORY_IN_USE':
      return 'No se puede eliminar: la categoría tiene libros asociados';
    default:
      return error.errors[0]?.message ?? error.detail;
  }
}
