# Plan 002: Autenticación y autorización con JWT

## Modelo de datos (tablas, restricciones, migraciones)
- Tabla existente `usuario` (creada en spec 001):
  - Agregar columna `password_hash VARCHAR(255) NOT NULL` (o nullable en migración si hay datos semilla, y `NOT NULL` tras poblar; en dev/test con seed se puede definir un hash BCrypt por defecto o actualizar).
  - Agregar columna `rol VARCHAR(20) NOT NULL DEFAULT 'CLIENTE'` con `CHECK (rol IN ('CLIENTE', 'ADMIN'))`.
  - Garantizar unicidad de `email` en minúsculas: constraint/índice `UNIQUE` sobre `email` (y normalización a `lowercase` en backend; opcionalmente `CHECK (email = LOWER(email))` en PostgreSQL).
- Nueva migración Liquibase (inmutable) en `backend/src/main/resources/db/changelog/`.

## Endpoints (método, ruta, request, response, códigos de error, roles)
- `POST /api/v1/auth/registro` (público):
  - Request: `{ nombre, email, password }` (validación: `email` válido, `password` mínimo 8 caracteres, `nombre` no vacío).
  - Response `201 Created`: `{ token, usuario: { id, nombre, email, rol } }`.
  - Errores: `400 Bad Request` (validación), `409 Conflict` (email ya registrado) — ambos en formato RFC 7807.
- `POST /api/v1/auth/login` (público):
  - Request: `{ email, password }`.
  - Response `200 OK`: `{ token, usuario: { id, nombre, email, rol } }`.
  - Errores: `400 Bad Request` (formato inválido), `401 Unauthorized` (credenciales inválidas) — RFC 7807.
- `POST /api/v1/reservas` (rol `CLIENTE` o `ADMIN` autenticado):
  - Se elimina `usuarioId` del request body; se obtiene del `Authentication` / principal del contexto de seguridad (JWT).
  - Sin token o token inválido/expirado → `401 Unauthorized`.
- Endpoints públicos explícitos:
  - `/api/v1/auth/**`
  - `GET /api/v1/canchas/{id}/disponibilidad`
  - Documentación OpenAPI / Swagger (`/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`).
- Cualquier otro endpoint → requiere autenticación (`401 Unauthorized` si falta token, `403 Forbidden` si el rol no alcanza).

## Backend (clases y responsabilidades)
- Dependencias en `backend/pom.xml`: `spring-boot-starter-security` y librería JWT (`io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson`).
- `config/SecurityConfig`: `SecurityFilterChain` stateless (`SessionCreationPolicy.STATELESS`), `BCryptPasswordEncoder`, `AuthenticationManager`, reglas de autorización y registro del filtro JWT + `AuthenticationEntryPoint` / `AccessDeniedHandler` en formato RFC 7807.
- `security/JwtService`: generación y validación de tokens JWT (firma HS256 con secreto y TTL configurables en `application.yml` / variables de entorno).
- `security/JwtAuthenticationFilter`: `OncePerRequestFilter` que lee `Authorization: Bearer <token>`, valida el JWT y puebla el `SecurityContextHolder`.
- `domain/Rol`: enum `CLIENTE`, `ADMIN`.
- `domain/Usuario`: incorporar `passwordHash` y `rol`.
- `service/AuthService`: `registrar(...)` (normaliza email a minúsculas, valida unicidad, hashea con BCrypt, asigna `CLIENTE`, persiste y emite JWT) y `login(...)` (autentica credenciales, emite JWT).
- `controller/AuthController`: expone `/api/v1/auth/registro` y `/api/v1/auth/login` con DTOs explícitos (nunca expone entidades JPA).
- `controller/ReservaController` y `service/ReservaService`: eliminar `usuarioId` del DTO de creación y tomarlo del usuario autenticado.

## Frontend (rutas, componentes, servicios, estado)
- `features/auth/`:
  - `AuthService`: `login()`, `registro()`, `logout()` (limpia token/sesión de `localStorage` y redirige a `/login`), signals para estado de usuario autenticado y rol.
  - `authInterceptor` (funcional): adjunta `Authorization: Bearer <token>` a las requests; ante `401 Unauthorized` limpia la sesión y redirige a `/login`.
  - `authGuard` / `roleGuard`: protegen rutas que requieren autenticación o rol específico (`CLIENTE`, `ADMIN`).
  - Componentes `LoginComponent` (`/login`) y `RegistroComponent` (`/registro`) con formularios reactivos y validación (email válido, password >= 8 caracteres).
- Integración en flujo de reservas: eliminar envío manual de `usuarioId` al confirmar reserva; mostrar botón de cerrar sesión cuando haya sesión activa.

## Decisiones y alternativas (enlazar ADR)
- Autenticación stateless con JWT en lugar de sesiones con cookies: simplifica CORS y desacopla backend/frontend (documentar en `docs/adr/0006-autenticacion-jwt-stateless.md` si se requiere).
- Normalización de email a minúsculas en aplicación + `UNIQUE` en PostgreSQL en lugar de `CITEXT`: evita extensiones adicionales en PostgreSQL y mantiene portabilidad.

## Estrategia de tests
- **Backend (integración contra PostgreSQL real / Testcontainers):**
  - Registro exitoso (`201`), email duplicado case-insensitive (`409`), validaciones (`400`).
  - Login exitoso (`200`), credenciales inválidas (`401`).
  - `POST /api/v1/reservas` sin token (`401`), con token expirado/inválido (`401`), con token válido (`201` asociando al usuario del token).
  - `GET /api/v1/canchas/{id}/disponibilidad` accesible sin token (`200`).
- **Frontend (unitarios):**
  - `AuthService` (login, registro, logout).
  - `authInterceptor` (adjunta header Bearer y maneja `401`).
  - `authGuard` / `roleGuard`.

## Riesgos
- Romper tests existentes de spec 001 en `POST /api/v1/reservas` al quitar `usuarioId` y exigir JWT: se deben actualizar esos tests para autenticar un usuario de prueba.
- Secreto JWT hardcodeado en `application.yml`: usar variable de entorno con valor por defecto solo para desarrollo/tests locales.
