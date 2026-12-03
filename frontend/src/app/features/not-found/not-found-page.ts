import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EmptyState } from '../../shared/empty-state';

@Component({
  selector: 'app-not-found-page',
  imports: [EmptyState, RouterLink],
  template: `
    <app-empty-state message="Página no encontrada">
      <a class="button" routerLink="/">Volver al catálogo</a>
    </app-empty-state>
  `,
})
export class NotFoundPage {}
