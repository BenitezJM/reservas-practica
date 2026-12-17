import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, RouterStateSnapshot, UrlTree } from '@angular/router';
import { authGuard, roleGuard } from './auth.guard';
import { AuthService } from './auth.service';

describe('authGuard y roleGuard', () => {
  const dummyRoute = {} as ActivatedRouteSnapshot;
  const dummyState = {} as RouterStateSnapshot;

  function setup(isAuth: boolean, rol?: 'CLIENTE' | 'ADMIN') {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            isAuthenticated: () => isAuth,
            usuario: () => (rol ? { id: 1, email: 'a@b.com', nombre: 'A', rol } : null)
          }
        }
      ]
    });
  }

  it('authGuard permite acceso si está autenticado', () => {
    setup(true, 'CLIENTE');
    const result = TestBed.runInInjectionContext(() => authGuard(dummyRoute, dummyState));
    expect(result).toBe(true);
  });

  it('authGuard redirige a /login si no está autenticado', () => {
    setup(false);
    const result = TestBed.runInInjectionContext(() => authGuard(dummyRoute, dummyState));
    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe('/login');
  });

  it('roleGuard permite acceso si coincide el rol', () => {
    setup(true, 'ADMIN');
    const result = TestBed.runInInjectionContext(() => roleGuard('ADMIN')(dummyRoute, dummyState));
    expect(result).toBe(true);
  });

  it('roleGuard redirige a / si el rol no coincide', () => {
    setup(true, 'CLIENTE');
    const result = TestBed.runInInjectionContext(() => roleGuard('ADMIN')(dummyRoute, dummyState));
    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe('/');
  });
});
