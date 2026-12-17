export type RolUsuario = 'CLIENTE' | 'ADMIN';

export interface UsuarioAuth {
  id: number;
  email: string;
  nombre: string;
  rol: RolUsuario;
}

export interface AuthResponse {
  token: string;
  usuario: UsuarioAuth;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegistroRequest {
  nombre: string;
  email: string;
  password: string;
}
