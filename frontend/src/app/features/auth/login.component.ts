import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule, RouterLink],
  templateUrl: './login.component.html',
  styleUrl: './login.component.css',
})
export class LoginComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly email = signal('');
  readonly password = signal('');
  readonly error = signal<string | null>(null);
  readonly cargando = signal(false);

  onSubmit(): void {
    if (!this.email().trim() || !this.password()) {
      this.error.set('Completá email y contraseña.');
      return;
    }

    this.cargando.set(true);
    this.error.set(null);

    this.authService
      .login({ email: this.email().trim(), password: this.password() })
      .subscribe({
        next: () => {
          this.cargando.set(false);
          void this.router.navigate(['/']);
        },
        error: () => {
          this.cargando.set(false);
          this.error.set('Credenciales inválidas.');
        },
      });
  }
}
