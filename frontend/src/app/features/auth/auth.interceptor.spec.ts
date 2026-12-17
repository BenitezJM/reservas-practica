import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authService: AuthService;
  let router: Router;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([])
      ]
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('agrega header Authorization Bearer cuando hay token', () => {
    authService.login({ email: 'a@b.com', password: 'password123' }).subscribe();
    httpMock.expectOne('/api/v1/auth/login').flush({
      token: 'mi-jwt',
      usuario: { id: 1, email: 'a@b.com', nombre: 'A', rol: 'CLIENTE' }
    });

    http.get('/api/v1/reservas').subscribe();
    const req = httpMock.expectOne('/api/v1/reservas');
    expect(req.request.headers.get('Authorization')).toBe('Bearer mi-jwt');
    req.flush([]);
  });

  it('hace logout ante un 401 en endpoints protegidos', () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const logoutSpy = vi.spyOn(authService, 'logout');

    http.get('/api/v1/reservas').subscribe({ error: () => {} });
    const req = httpMock.expectOne('/api/v1/reservas');
    req.flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(logoutSpy).toHaveBeenCalled();
  });
});
