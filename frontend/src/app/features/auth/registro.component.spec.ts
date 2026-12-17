import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { RegistroComponent } from './registro.component';

describe('RegistroComponent', () => {
  let authServiceMock: { registrar: ReturnType<typeof vi.fn> };
  let router: Router;

  beforeEach(async () => {
    authServiceMock = {
      registrar: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [RegistroComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authServiceMock },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
  });

  it('valida que la contraseña tenga al menos 8 caracteres', () => {
    const fixture = TestBed.createComponent(RegistroComponent);
    fixture.componentInstance.nombre.set('Ana');
    fixture.componentInstance.email.set('ana@test.com');
    fixture.componentInstance.password.set('1234567');
    fixture.componentInstance.onSubmit();

    expect(fixture.componentInstance.error()).toContain('8 caracteres');
    expect(authServiceMock.registrar).not.toHaveBeenCalled();
  });

  it('llama a AuthService.registrar y redirige a / si es exitoso', () => {
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    authServiceMock.registrar.mockReturnValue(
      of({
        token: 'jwt',
        usuario: { id: 1, email: 'ana@test.com', nombre: 'Ana', rol: 'CLIENTE' },
      })
    );

    const fixture = TestBed.createComponent(RegistroComponent);
    fixture.componentInstance.nombre.set('Ana');
    fixture.componentInstance.email.set('ana@test.com');
    fixture.componentInstance.password.set('password123');
    fixture.componentInstance.onSubmit();

    expect(authServiceMock.registrar).toHaveBeenCalledWith({
      nombre: 'Ana',
      email: 'ana@test.com',
      password: 'password123',
    });
    expect(navigateSpy).toHaveBeenCalledWith(['/']);
  });

  it('muestra mensaje específico si el email ya existe (409)', () => {
    authServiceMock.registrar.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409 }))
    );

    const fixture = TestBed.createComponent(RegistroComponent);
    fixture.componentInstance.nombre.set('Ana');
    fixture.componentInstance.email.set('ana@test.com');
    fixture.componentInstance.password.set('password123');
    fixture.componentInstance.onSubmit();

    expect(fixture.componentInstance.error()).toContain('Ya existe una cuenta');
  });
});
