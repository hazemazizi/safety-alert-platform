import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Auth } from './auth';
import { Role } from './models';

/** Lets only these roles in. Others go to their own first page, or to the sign-in page. */
export function allow(...roles: Role[]): CanActivateFn {
  return () => {
    const auth = inject(Auth);
    const router = inject(Router);
    if (!auth.token()) {
      return router.createUrlTree(['/login']);
    }
    return roles.includes(auth.role()!) || router.createUrlTree([auth.home()]);
  };
}

/** Sends people who are already signed in to their first page. */
export const signedOut: CanActivateFn = () => {
  const auth = inject(Auth);
  return !auth.token() || inject(Router).createUrlTree([auth.home()]);
};
