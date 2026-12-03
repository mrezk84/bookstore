import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiError } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { applyServerErrors, errorText, notBlank } from '../../core/forms';
import { safeReturnUrl } from '../../core/return-url';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink, ErrorMessage],
  template: `
    <div class="auth-card panel">
    <h1>Entrar</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" />
    }
    <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <label>Email
        <input type="email" formControlName="email" autocomplete="email" />
        <span class="field-error">{{ errorText(form.controls.email) }}</span>
      </label>
      <label>Contraseña
        <input type="password" formControlName="password" autocomplete="current-password" />
        <span class="field-error">{{ errorText(form.controls.password) }}</span>
      </label>
      <button type="submit" [disabled]="pending()">Entrar</button>
    </form>
    <p>¿No tienes cuenta? <a routerLink="/register" queryParamsHandling="preserve">Regístrate</a></p>
    </div>
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly errorText = errorText;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, notBlank, Validators.maxLength(254)]],
    password: ['', [Validators.required, notBlank]],
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email.trim(), password).subscribe({
      next: (user) => {
        const returnUrl = safeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl'));
        void this.router.navigateByUrl(returnUrl ?? (user.role === 'ADMIN' ? '/admin/books' : '/'));
      },
      error: (error: ApiError) => {
        this.pending.set(false);
        this.error.set(applyServerErrors(this.form, error));
      },
    });
  }
}
