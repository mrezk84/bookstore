import { AbstractControl, FormGroup, ValidationErrors, ValidatorFn } from '@angular/forms';
import { ApiError } from './api-error';

/** No acepta textos formados solo por espacios (equivale a `@NotBlank`). */
export const notBlank: ValidatorFn = ({ value }) =>
  typeof value === 'string' && value.trim() === '' ? { required: true } : null;

/** BCrypt solo usa los primeros 72 bytes. */
export const maxBytes =
  (max: number): ValidatorFn =>
  ({ value }) =>
    new TextEncoder().encode(value ?? '').length > max ? { maxBytes: true } : null;

export const twoDecimals: ValidatorFn = ({ value }) =>
  value === null || value === '' || /^\d{1,8}(\.\d{1,2})?$/.test(String(value)) ? null : { decimals: true };

export const integer: ValidatorFn = ({ value }) =>
  value === null || value === '' || Number.isInteger(value) ? null : { integer: true };

export function errorText(control: AbstractControl): string | null {
  const errors: ValidationErrors | null = control.errors;
  if (!errors || !(control.touched || errors['server'])) {
    return null;
  }
  if (errors['server']) return errors['server'];
  if (errors['required']) return 'Este campo es obligatorio';
  if (errors['email']) return 'Email no válido';
  if (errors['minlength']) return `Mínimo ${errors['minlength'].requiredLength} caracteres`;
  if (errors['maxlength']) return `Máximo ${errors['maxlength'].requiredLength} caracteres`;
  if (errors['maxBytes']) return 'La contraseña es demasiado larga';
  if (errors['min']) return `El mínimo es ${errors['min'].min}`;
  if (errors['max']) return `El máximo es ${errors['max'].max}`;
  if (errors['decimals']) return 'Usa como máximo 2 decimales';
  if (errors['integer']) return 'Debe ser un número entero';
  if (errors['pattern']) return 'Formato no válido';
  return 'Valor no válido';
}

/** Coloca los errores del servidor junto a cada campo; devuelve el mensaje general. */
export function applyServerErrors(form: FormGroup, error: ApiError): string {
  const unmatched: string[] = [];
  for (const { field, message } of error.errors) {
    const control = form.get(field);
    if (control) {
      control.setErrors({ server: message });
    } else {
      unmatched.push(`${field}: ${message}`);
    }
  }
  return unmatched.length ? unmatched.join('. ') : error.detail;
}
