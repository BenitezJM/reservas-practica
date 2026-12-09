# Tareas 002: Autenticación y autorización con JWT

Cada tarea: pequeña, verificable y con su test.

- [ ] T1 — Agregar dependencias `spring-boot-starter-security` y `jjwt` en `backend/pom.xml` y configuración base de JWT (secreto y TTL) en `application.yml` — verificación: `./mvnw test-compile`.
- [ ] T2 — Crear migración Liquibase para agregar `password_hash`, `rol` (`CLIENTE`/`ADMIN`) y unicidad de `email` en minúsculas en `usuario`, y actualizar entidad `Usuario` + enum `Rol` — verificación: `./mvnw verify` (migración aplica en PostgreSQL).
- [ ] T3 — Implementar `JwtService`, `JwtAuthenticationFilter` y `SecurityConfig` (stateless, BCrypt, endpoints públicos explícitos y respuestas `401`/`403` en RFC 7807) — verificación: tests de contexto y seguridad.
- [ ] T4 — Implementar `AuthService` y `AuthController` (`POST /api/v1/auth/registro` y `POST /api/v1/auth/login`) con DTOs y validaciones (password >= 8, email normalizado) — verificación: tests de integración contra PostgreSQL (201, 409, 400, 200, 401).
- [ ] T5 — Actualizar `POST /api/v1/reservas` para obtener el usuario autenticado desde el JWT (eliminando `usuarioId` del request) y actualizar tests de spec 001 — verificación: `./mvnw verify` completo en verde.
- [ ] T6 — Implementar `AuthService`, `authInterceptor` (Bearer + manejo de `401`), `authGuard`/`roleGuard` y `logout` en Angular (`features/auth/`) — verificación: `npm test` en `frontend/`.
- [ ] T7 — Implementar `LoginComponent` y `RegistroComponent` en Angular, configurar rutas y actualizar flujo de confirmación de reserva — verificación: `npm test` y build de `frontend/`.
