import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  let authServiceMock: { login: ReturnType<typeof vi.fn> };
  let router: Router;

  beforeEach(async () => {
    authServiceMock = {
      login: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authServiceMock },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
  });

  it('muestra error si faltan campos', () => {
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.componentInstance.onSubmit();

    expect(fixture.componentInstance.error()).toBe('Completá email y contraseña.');
    expect(authServiceMock.login).not.toHaveBeenCalled();
  });

  it('llama a AuthService.login y redirige a / si es exitoso', () => {
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    authServiceMock.login.mockReturnValue(
      of({
        token: 'jwt',
        usuario: { id: 1, email: 'ana@test.com', nombre: 'Ana', rol: 'CLIENTE' },
      })
    );

    const fixture = TestBed.createComponent(LoginComponent);
    fixture.componentInstance.email.set('ana@test.com');
    fixture.componentInstance.password.set('password123');
    fixture.componentInstance.onSubmit();

    expect(authServiceMock.login).toHaveBeenCalledWith({
      email: 'ana@test.com',
      password: 'password123',
    });
    expect(navigateSpy).toHaveBeenCalledWith(['/']);
  });

  it('muestra mensaje de error si login falla', () => {
    authServiceMock.login.mockReturnValue(throwError(() => new Error('401')));

    const fixture = TestBed.createComponent(LoginComponent);
    fixture.componentInstance.email.set('ana@test.com');
    fixture.componentInstance.password.set('wrong');
    fixture.componentInstance.onSubmit();

    expect(fixture.componentInstance.error()).toBe('Credenciales inválidas.');
  });
});
