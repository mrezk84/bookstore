import { HttpErrorResponse } from '@angular/common/http';

export interface FieldViolation { field: string; message: string }

/** Forma normalizada de un `ProblemDetail` de la API. */
export class ApiError {
  constructor(
    readonly status: number,
    readonly code: string,
    readonly detail: string,
    readonly errors: FieldViolation[] = [],
    readonly bookId?: number,
    readonly availableStock?: number,
  ) {}

  /** Sin respuesta o error del servidor: la operación pudo haberse aplicado. */
  get outcomeUnknown(): boolean {
    return this.status === 0 || this.status >= 500;
  }

  static from(error: unknown): ApiError {
    if (error instanceof ApiError) {
      return error;
    }
    if (!(error instanceof HttpErrorResponse)) {
      return new ApiError(0, 'UNKNOWN', 'Ocurrió un error inesperado');
    }
    if (error.status === 0) {
      return new ApiError(0, 'NETWORK', 'No se pudo conectar con el servidor');
    }
    const body = (typeof error.error === 'object' && error.error) || {};
    return new ApiError(
      error.status,
      body.code ?? 'UNKNOWN',
      body.detail ?? 'Ocurrió un error inesperado',
      body.errors ?? [],
      body.bookId,
      body.availableStock,
    );
  }
}
