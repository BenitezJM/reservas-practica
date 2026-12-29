# Plan 003: Panel de administración (Rol ADMIN)

## Arquitectura y decisiones
- **Seguridad:**
  - `SecurityConfig` ya protege `/api/v1/admin/**` exigiendo `hasRole("ADMIN")` (o se agrega explícitamente si no está).
  - Un `CLIENTE` autenticado que acceda a `/api/v1/admin/**` recibe `403 Forbidden` en formato RFC 7807.
- **Bootstrap del primer ADMIN:**
  - Nueva migración Liquibase que inserta el usuario `ADMIN` inicial con contraseña hasheada con BCrypt (si no existe).
- **Backend (`/api/v1/admin/**`):**
  - **Complejos (`AdminComplejoController`, `AdminComplejoService`):**
    - `GET /api/v1/admin/complejos` — listar todos los complejos (incluyendo inactivos).
    - `POST /api/v1/admin/complejos` — crear complejo (`nombre`, `direccion`, `horarioApertura`, `horarioCierre`, `activo`).
    - `PUT /api/v1/admin/complejos/{id}` — actualizar complejo.
    - `PATCH /api/v1/admin/complejos/{id}/estado` — activar/desactivar complejo.
    - Validación: `horarioApertura < horarioCierre` (`400 Bad Request` si no se cumple).
  - **Canchas (`AdminCanchaController`, `AdminCanchaService`):**
    - `GET /api/v1/admin/canchas?complejoId=...` — listar canchas (opcionalmente filtradas por complejo, incluyendo inactivas).
    - `POST /api/v1/admin/canchas` — crear cancha (`complejoId`, `nombre`, `deporte`, `precioHora`, `activo`).
    - `PUT /api/v1/admin/canchas/{id}` — actualizar cancha.
    - `PATCH /api/v1/admin/canchas/{id}/estado` — activar/desactivar cancha.
    - Validación: `precioHora > 0` (`400 Bad Request`), `complejoId` existente (`404 Not Found`).
    - Asegurar que el flujo público de disponibilidad (SPEC 001) filtre canchas/complejos inactivos.
  - **Reservas (`AdminReservaController`, `AdminReservaService`):**
    - `GET /api/v1/admin/reservas?fecha=...&canchaId=...&estado=...` — listar reservas con filtros opcionales.
    - `PATCH /api/v1/admin/reservas/{id}/cancelar` — cancelar una reserva activa (`CANCELADA`). Si ya está `CANCELADA` → `409 Conflict`; si no existe → `404 Not Found`.
- **Frontend (`features/admin/`):**
  - Ruta `/admin` protegida con `authGuard` y `roleGuard('ADMIN')`.
  - `AdminService` para comunicarse con `/api/v1/admin/**`.
  - Vistas/componentes:
    - Gestión de Complejos y Canchas (listado, alta, edición con `horarioApertura`/`horarioCierre` y `precioHora`, toggle activo/inactivo).
    - Gestión de Reservas (listado con filtros por fecha, cancha y estado + acción de cancelar).

## DTOs (contratos)
- **Complejos:**
  - `ComplejoRequest`: `nombre` (`@NotBlank`), `direccion` (`@NotBlank`), `horarioApertura` (`@NotNull LocalTime`), `horarioCierre` (`@NotNull LocalTime`), `activo` (`boolean`).
  - `ComplejoResponse`: `id`, `nombre`, `direccion`, `horarioApertura`, `horarioCierre`, `activo`.
- **Canchas:**
  - `CanchaRequest`: `complejoId` (`@NotNull`), `nombre` (`@NotBlank`), `deporte` (`@NotNull Deporte`: `FUTBOL`, `PADEL`, `TENIS`, `BASQUET`, `VOLEY`), `precioHora` (`@NotNull @Positive BigDecimal`), `activo` (`boolean`).
  - `CanchaResponse`: `id`, `complejoId`, `complejoNombre`, `nombre`, `deporte` (`Deporte`), `precioHora`, `activo`.
- **Estado compartido:**
  - `EstadoRequest`: `activo` (`@NotNull Boolean`).
- **Reservas (Admin):**
  - `AdminReservaResponse`: `id`, `canchaId`, `canchaNombre`, `usuarioId`, `usuarioEmail`, `fecha`, `horaInicio`, `horaFin`, `estado`, `precioTotal`.

## Estrategia de verificación
- Backend: tests de integración contra PostgreSQL (Neon) con `./mvnw clean verify` cubriendo `401`/`403`, CRUD de complejos/canchas, validaciones (`400`/`404`/`409`) y cancelación de reservas.
- Frontend: tests unitarios con `npm test -- --watch=false` para `AdminService` y componentes de `/admin`, más build de producción.
