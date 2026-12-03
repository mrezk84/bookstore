import { Component, input } from '@angular/core';

@Component({
  selector: 'app-empty-state',
  template: `<div class="empty"><p>{{ message() }}</p><ng-content /></div>`,
})
export class EmptyState {
  readonly message = input.required<string>();
}
