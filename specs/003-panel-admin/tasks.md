# Tareas 003: Panel de administración (Rol ADMIN)

Cada tarea: pequeña, verificable y con su test.

- [x] T1 — Crear migración Liquibase para dar de alta el primer usuario `ADMIN` (email + password BCrypt) y verificar que `SecurityConfig` proteja `/api/v1/admin/**` con rol `ADMIN` (`403` para `CLIENTE`) — verificación: `./mvnw clean verify`.
- [ ] T2 — Implementar `AdminComplejoController`, `AdminComplejoService` y DTOs (`GET`, `POST`, `PUT`, `PATCH estado`) con validación `horarioApertura < horarioCierre` — verificación: tests de integración contra PostgreSQL (`200`, `201`, `400`, `404`, `403`).
- [ ] T3 — Implementar `AdminCanchaController`, `AdminCanchaService` y DTOs (`GET`, `POST`, `PUT`, `PATCH estado`) con validación `precioHora > 0` y asegurar que el flujo público ignore canchas/complejos inactivos — verificación: tests de integración contra PostgreSQL.
- [ ] T4 — Implementar `AdminReservaController` y `AdminReservaService` (`GET` con filtros `fecha`/`canchaId`/`estado` y `PATCH cancelar` con `409` si ya está `CANCELADA`) — verificación: `./mvnw clean verify` completo en verde.
- [ ] T5 — Implementar `AdminService` en Angular (`features/admin/`) y configurar ruta `/admin` protegida con `authGuard` + `roleGuard('ADMIN')` — verificación: `npm test -- --watch=false` en `frontend/`.
- [ ] T6 — Implementar vistas de administración de Complejos y Canchas en Angular (alta, edición con horarios y precio, activar/desactivar) — verificación: `npm test -- --watch=false`.
- [ ] T7 — Implementar vista de administración de Reservas en Angular (filtros por fecha/cancha/estado y botón de cancelar) — verificación: `npm test -- --watch=false` y build de `frontend/`.
