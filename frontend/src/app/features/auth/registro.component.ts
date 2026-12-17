import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-registro',
  imports: [FormsModule, RouterLink],
  templateUrl: './registro.component.html',
  styleUrl: './login.component.css',
})
export class RegistroComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly nombre = signal('');
  readonly email = signal('');
  readonly password = signal('');
  readonly error = signal<string | null>(null);
  readonly cargando = signal(false);

  onSubmit(): void {
    if (!this.nombre().trim() || !this.email().trim() || this.password().length < 8) {
      this.error.set('Completá nombre, email válido y una contraseña de al menos 8 caracteres.');
      return;
    }

    this.cargando.set(true);
    this.error.set(null);

    this.authService
      .registrar({
        nombre: this.nombre().trim(),
        email: this.email().trim(),
        password: this.password(),
      })
      .subscribe({
        next: () => {
          this.cargando.set(false);
          void this.router.navigate(['/']);
        },
        error: (err: unknown) => {
          this.cargando.set(false);
          if (err instanceof HttpErrorResponse && err.status === 409) {
            this.error.set('Ya existe una cuenta registrada con ese email.');
          } else {
            this.error.set('No se pudo completar el registro.');
          }
        },
      });
  }
}
