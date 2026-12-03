import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { Role } from './models';

function roleGuard(role: Role): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.token()) {
      return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }
    return auth.currentUser()?.role === role || router.createUrlTree(['/']);
  };
}

export const customerGuard = roleGuard('CUSTOMER');
export const adminGuard = roleGuard('ADMIN');

export const guestGuard: CanActivateFn = () => {
  const router = inject(Router);
  return !inject(AuthService).token() || router.createUrlTree(['/']);
};
