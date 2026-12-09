# Spec 002: Autenticación y autorización con JWT

## Contexto y objetivo
En la spec `001-disponibilidad-y-reserva` se utilizó un `usuarioId` provisional en el body de `POST /api/v1/reservas` (ADR 0005). Esta spec introduce registro, inicio de sesión con JWT y control de acceso por roles (`CLIENTE`, `ADMIN`) tanto en backend como en frontend, para que cada reserva quede asociada al usuario autenticado real.

## Alcance
Incluye:
- Registro de nuevos usuarios (`CLIENTE` por defecto) con contraseña hasheada (BCrypt).
- Inicio de sesión con email y contraseña devolviendo un token JWT.
- Protección de endpoints en Spring Security (stateless con JWT) y extracción del usuario autenticado en `POST /api/v1/reservas` (eliminando `usuarioId` del request). Endpoints públicos explícitos: `/api/v1/auth/**`, `GET /api/v1/canchas/{id}/disponibilidad` y documentación OpenAPI/Swagger.
- Soporte del rol `ADMIN` en modelo/JWT/guards (sin endpoints exclusivos de `ADMIN` en esta spec).
- Pantallas de login y registro en Angular (`features/auth/`), cierre de sesión (limpieza de sesión y redirección a login), interceptor HTTP funcional para adjuntar el token JWT (y limpiar sesión + redirigir a login ante `401`) y guards por rol.

Excluye:
- Recuperación de contraseña por email, OAuth2/social login, refresh tokens y verificación de email.

## Historias de usuario
- Como visitante, quiero registrarme con mi nombre, email y contraseña para poder reservar canchas.
- Como usuario registrado, quiero iniciar sesión con mi email y contraseña para obtener una sesión activa.
- Como `CLIENTE` autenticado, quiero que mis reservas se asocien automáticamente a mi cuenta sin enviar mi `usuarioId` manualmente.

## Reglas de negocio
- **R7 — Unicidad de email:** No pueden existir dos usuarios con el mismo email (case-insensitive). El email se normaliza a minúsculas y su unicidad se garantiza también en PostgreSQL (`UNIQUE` en una nueva migración Liquibase).
- **R8 — Seguridad de credenciales:** Las contraseñas tienen un mínimo de 8 caracteres (sin requisitos adicionales de símbolos o números) y se almacenan únicamente como hash BCrypt, nunca en texto plano ni en respuestas de API.
- **R9 — Rol por defecto:** Todo usuario registrado por el endpoint público recibe el rol `CLIENTE`.
- **R10 — Identidad desde el token:** `POST /api/v1/reservas` toma el usuario autenticado del contexto de seguridad (JWT), no del body.

## Criterios de aceptación
- [ ] Dado un email nuevo y contraseña válida, cuando se envía `POST /api/v1/auth/registro`, entonces se crea el usuario con rol `CLIENTE` y se devuelve `201 Created` con el token JWT.
- [ ] Dado un email ya registrado, cuando se intenta registrar nuevamente, entonces el backend responde `409 Conflict` (RFC 7807).
- [ ] Dado credenciales válidas, cuando se envía `POST /api/v1/auth/login`, entonces el backend responde `200 OK` con el token JWT y datos básicos del usuario.
- [ ] Dado credenciales inválidas, cuando se envía `POST /api/v1/auth/login`, entonces el backend responde `401 Unauthorized` (RFC 7807).
- [ ] Dado un usuario sin token, cuando intenta `POST /api/v1/reservas`, entonces el backend responde `401 Unauthorized`.
- [ ] Dado un usuario autenticado en el frontend, cuando confirma una reserva, entonces el interceptor adjunta `Authorization: Bearer <token>` y la reserva queda asociada a su usuario.

## Casos borde y errores
- Token JWT expirado o con firma inválida → `401 Unauthorized`.
- Usuario intentando acceder a una ruta protegida sin rol suficiente → `403 Forbidden`.
- Contraseña menor a 8 caracteres o email con formato inválido → `400 Bad Request` (RFC 7807).

## Preguntas abiertas
Ninguna. (Resuelto: `GET /api/v1/canchas/{id}/disponibilidad` permanece público).
