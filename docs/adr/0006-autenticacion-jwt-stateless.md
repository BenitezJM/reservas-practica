# ADR 0006: Autenticación stateless con JWT y normalización de email

- Estado: aceptada (reemplaza a [ADR 0005](0005-identidad-usuario-provisional.md))
- Contexto: en la spec 001 se usó un `usuarioId` provisional en el body de `POST /api/v1/reservas` (ADR 0005). La spec 002 introduce registro, login y autorización por roles (`CLIENTE`, `ADMIN`) entre el backend Spring Boot y el frontend Angular. Además, se requiere unicidad de email *case-insensitive* garantizada también en PostgreSQL.
- Decisión:
  - Usar autenticación **stateless con JWT** (firma HS256 con secreto y TTL configurables por entorno) enviada en el header `Authorization: Bearer <token>`, con contraseñas hasheadas mediante BCrypt.
  - Normalizar el `email` a minúsculas en la capa de aplicación y garantizar la unicidad mediante restricción `UNIQUE` en PostgreSQL.
  - Eliminar `usuarioId` del request de `POST /api/v1/reservas` y obtener la identidad del usuario autenticado desde el `SecurityContextHolder`.
- Alternativas:
  - Sesiones stateful en servidor con cookies (`JSESSIONID`): descartada porque acopla el estado al servidor, complica CORS/CSRF y dificulta escalar horizontalmente sin store de sesiones.
  - Tipo `CITEXT` en PostgreSQL para unicidad *case-insensitive*: descartada para evitar depender de extensiones adicionales de PostgreSQL y mantener la solución simple y portable.
- Consecuencias:
  - El backend no mantiene estado de sesión; la revocación inmediata de tokens antes de su expiración queda fuera de alcance (aceptable para esta etapa sin refresh tokens).
  - Al cerrar sesión o recibir `401`, el frontend simplemente descarta el token local y redirige a `/login`.
  - Se actualiza el contrato de `POST /api/v1/reservas` (y sus tests de la spec 001) para exigir JWT válido.
