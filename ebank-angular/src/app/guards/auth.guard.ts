import { ActivatedRouteSnapshot, CanActivateFn } from '@angular/router';
import { AuthGuardData, createAuthGuard } from 'keycloak-angular';

const isAccessAllowed = async (
  route: ActivatedRouteSnapshot,
  _state: unknown,
  authData: AuthGuardData
): Promise<boolean> => {
  const requiredRole = route.data['role'];
  if (!authData.authenticated) {
    return false;
  }
  return !requiredRole || authData.grantedRoles.realmRoles.includes(requiredRole);
};

export const authGuard = createAuthGuard<CanActivateFn>(isAccessAllowed);
