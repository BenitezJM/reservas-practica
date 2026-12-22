# Spec 003: Panel de administración (Rol ADMIN)

## Contexto y objetivo
Permitir que los usuarios con rol `ADMIN` gestionen la oferta deportiva (complejos y canchas) y supervisen las reservas del sistema desde un panel dedicado, sin depender de carga manual en base de datos.

## Alcance
Incluye:
- Bootstrap del primer usuario `ADMIN` mediante migración Liquibase (con contraseña hasheada con BCrypt).
- Backend: endpoints bajo `/api/v1/admin/**` protegidos exclusivamente para el rol `ADMIN`:
  - Gestión de **Complejos**: listar, crear, actualizar (incluyendo horario de apertura y cierre) y activar/desactivar.
  - Gestión de **Canchas**: listar por complejo, crear, actualizar (nombre, deporte/superficie, precio por hora) y activar/desactivar.
  - Gestión de **Reservas**: listar con filtros básicos (fecha, cancha, estado) y cancelar una reserva existente.
- Frontend: sección `/admin` protegida por `authGuard` y `roleGuard` (`ADMIN`), con vistas para:
  - Administración de complejos y sus canchas.
  - Listado y cancelación de reservas.

Excluye:
- Reportes financieros, métricas avanzadas o exportación a CSV/PDF.
- Gestión de usuarios y alta/promoción de nuevos `ADMIN` desde la UI (se abordará en una futura spec).
- Configuración de horarios especiales, feriados o bloqueos por mantenimiento.

## Historias de usuario
- Como `ADMIN`, quiero crear y editar complejos y canchas para mantener actualizada la disponibilidad del sistema.
- Como `ADMIN`, quiero desactivar temporalmente una cancha o complejo para que no reciba nuevas reservas sin perder el historial.
- Como `ADMIN`, quiero ver las reservas filtradas por fecha, cancha o estado y poder cancelarlas si es necesario.

## Reglas de negocio
- R1: Solo usuarios autenticados con rol `ADMIN` pueden acceder a `/api/v1/admin/**` y a la ruta `/admin` en frontend. Un `CLIENTE` recibe `403 Forbidden` en API y es redirigido en UI.
- R2: No se pueden eliminar físicamente complejos o canchas que tengan reservas asociadas; se utiliza borrado lógico (`activo = false`).
- R3: Una cancha inactiva (`activo = false`) no debe aparecer disponible para nuevas reservas en el flujo público (SPEC 001).
- R4: El precio por hora de una cancha debe ser mayor a `0`.
- R5: Al cancelar una reserva desde administración, su estado pasa a `CANCELADA` y el horario vuelve a quedar disponible. No se puede cancelar una reserva ya `CANCELADA`.
- R6: Todo complejo debe tener un horario de apertura y cierre válido (`horarioApertura < horarioCierre`).

## Criterios de aceptación
- [ ] Dado un usuario con rol `CLIENTE`, cuando intenta acceder a cualquier endpoint `/api/v1/admin/**`, entonces recibe `403 Forbidden` (RFC 7807).
- [ ] Dado un `ADMIN` autenticado, cuando crea o edita un complejo o cancha con datos válidos, entonces se persiste en PostgreSQL y se refleja en el listado.
- [ ] Dado un `ADMIN` autenticado, cuando desactiva una cancha, entonces deja de mostrarse como disponible para nuevas reservas.
- [ ] Dado un `ADMIN` autenticado, cuando consulta reservas filtrando por fecha/cancha/estado, entonces obtiene los resultados paginados o filtrados correspondientes.
- [ ] Dado un `ADMIN` autenticado, cuando cancela una reserva activa, entonces su estado cambia a `CANCELADA` y el slot queda libre.

## Casos borde y errores
- Crear o actualizar un complejo con `horarioApertura >= horarioCierre` → `400 Bad Request`.
- Crear o actualizar una cancha con `precioHora <= 0` → `400 Bad Request`.
- Crear una cancha asociada a un `complejoId` inexistente → `404 Not Found`.
- Intentar cancelar una reserva inexistente → `404 Not Found`.
- Intentar cancelar una reserva ya `CANCELADA` → `409 Conflict` (o `400 Bad Request` según convención de dominio).

## Preguntas abiertas
Ninguna. (Resuelto: el horario de apertura y cierre por complejo se configura en esta spec, tanto en el alta como en la edición).
