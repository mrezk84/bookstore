import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiError } from '../../core/api-error';
import { AuthService, RegistrationLoginError } from '../../core/auth.service';
import { applyServerErrors, errorText, maxBytes, notBlank } from '../../core/forms';
import { safeReturnUrl } from '../../core/return-url';
import { ErrorMessage } from '../../shared/error-message';

@Component({
  selector: 'app-register-page',
  imports: [ReactiveFormsModule, RouterLink, ErrorMessage],
  template: `
    <div class="auth-card panel">
    <h1>Crear cuenta</h1>
    @if (error(); as message) {
      <app-error-message [message]="message" />
    }
    <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <label>Nombre completo
        <input formControlName="fullName" autocomplete="name" />
        <span class="field-error">{{ errorText(form.controls.fullName) }}</span>
      </label>
      <label>Email
        <input type="email" formControlName="email" autocomplete="email" />
        <span class="field-error">{{ errorText(form.controls.email) }}</span>
      </label>
      <label>Contraseña (mínimo 8 caracteres)
        <input type="password" formControlName="password" autocomplete="new-password" />
        <span class="field-error">{{ errorText(form.controls.password) }}</span>
      </label>
      <button type="submit" [disabled]="pending()">Registrarse</button>
    </form>
    <p>¿Ya tienes cuenta? <a routerLink="/login" queryParamsHandling="preserve">Entra</a></p>
    </div>
  `,
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly errorText = errorText;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    fullName: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    password: ['', [Validators.required, notBlank, Validators.minLength(8), maxBytes(72)]],
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    const { email, password, fullName } = this.form.getRawValue();
    this.auth.register(email, password, fullName.trim()).subscribe({
      next: () => {
        const returnUrl = safeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl'));
        void this.router.navigateByUrl(returnUrl ?? '/');
      },
      error: (error: ApiError | RegistrationLoginError) => {
        this.pending.set(false);
        if (error instanceof RegistrationLoginError) {
          this.error.set(error.message);
        } else if (error.code === 'EMAIL_TAKEN') {
          this.form.controls.email.setErrors({ server: error.detail });
          this.error.set(error.detail);
        } else {
          this.error.set(applyServerErrors(this.form, error));
        }
      },
    });
  }
}
