import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-error-message',
  template: `
    <div class="alert error" role="alert">
      <span>{{ message() }}</span>
      @if (retryable()) {
        <button type="button" class="secondary" (click)="retry.emit()">Reintentar</button>
      }
    </div>
  `,
})
export class ErrorMessage {
  readonly message = input.required<string>();
  readonly retryable = input(false);
  readonly retry = output<void>();
}
