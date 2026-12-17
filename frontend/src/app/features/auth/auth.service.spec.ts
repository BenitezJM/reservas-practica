import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthResponse } from './auth.models';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;
  let router: Router;

  const mockResponse: AuthResponse = {
    token: 'jwt-token-123',
    usuario: {
      id: 1,
      email: 'ana@test.com',
      nombre: 'Ana',
      rol: 'CLIENTE'
    }
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])]
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('inicia sin sesión si localStorage está vacío', () => {
    expect(service.isAuthenticated()).toBe(false);
    expect(service.token()).toBeNull();
    expect(service.usuario()).toBeNull();
  });

  it('login guarda token y usuario en signals y localStorage', () => {
    service.login({ email: 'ana@test.com', password: 'password123' }).subscribe((res) => {
      expect(res).toEqual(mockResponse);
    });

    const req = httpMock.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush(mockResponse);

    expect(service.isAuthenticated()).toBe(true);
    expect(service.token()).toBe('jwt-token-123');
    expect(service.usuario()).toEqual(mockResponse.usuario);
    expect(localStorage.getItem('auth_token')).toBe('jwt-token-123');
  });

  it('registrar guarda token y usuario en signals y localStorage', () => {
    service
      .registrar({ nombre: 'Ana', email: 'ana@test.com', password: 'password123' })
      .subscribe();

    const req = httpMock.expectOne('/api/v1/auth/registro');
    expect(req.request.method).toBe('POST');
    req.flush(mockResponse);

    expect(service.isAuthenticated()).toBe(true);
    expect(service.usuario()?.email).toBe('ana@test.com');
  });

  it('logout limpia sesión y redirige a /login', () => {
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    service.login({ email: 'ana@test.com', password: 'password123' }).subscribe();
    httpMock.expectOne('/api/v1/auth/login').flush(mockResponse);

    service.logout();

    expect(service.isAuthenticated()).toBe(false);
    expect(service.token()).toBeNull();
    expect(service.usuario()).toBeNull();
    expect(localStorage.getItem('auth_token')).toBeNull();
    expect(navigateSpy).toHaveBeenCalledWith(['/login']);
  });
});
