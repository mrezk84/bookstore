import { HttpContextToken, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../environments/environment';
import { ApiError } from './api-error';
import { AuthService } from './auth.service';
import { safeReturnUrl } from './return-url';

const isApiUrl = (url: string) => url.startsWith(`${environment.apiUrl}/`);

/** Lecturas públicas que se piden sin token: así un token rechazado no cierra la sesión. */
export const ANONYMOUS = new HttpContextToken(() => false);

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = isApiUrl(req.url) && !req.context.get(ANONYMOUS) ? inject(AuthService).token() : null;
  return next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req);
};

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return next(req).pipe(
    catchError((error: unknown) => {
      const apiError = ApiError.from(error);
      const unauthorized =
        apiError.status === 401 && isApiUrl(req.url) && !req.url.endsWith('/auth/login') && !req.context.get(ANONYMOUS);
      // Un 401 tardío de una sesión anterior no debe cerrar la actual
      const current = unauthorized ? auth.token() : null;
      if (unauthorized && (!current || req.headers.get('Authorization') === `Bearer ${current}`)) {
        auth.logout();
        if (!router.url.startsWith('/login')) {
          void router.navigate(['/login'], { queryParams: { returnUrl: safeReturnUrl(router.url) } });
        }
      }
      return throwError(() => apiError);
    }),
  );
};
