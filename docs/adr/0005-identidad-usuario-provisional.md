# ADR 0005: Identidad de usuario provisional en la creación de reservas

- Estado: aceptada (provisional)
- Contexto: la HU2 de la spec 001 exige que un cliente autenticado cree la reserva, pero el backend todavía no implementa autenticación (Spring Security / JWT). Sin embargo, `reserva.usuario_id` es `NOT NULL` con FK a `usuario`, y la respuesta del endpoint incluye `usuarioId`. Necesitamos una forma de identificar al usuario para no bloquear la T3.4 ni el frontend.
- Decisión: durante la spec 001, `POST /api/v1/reservas` recibe `usuarioId` en el body. El `ReservaService` valida que el usuario exista (`404`) y que su rol sea `CLIENTE` (`400`). La reserva se persiste con ese usuario y `estado = CONFIRMADA`.
- Alternativas:
  - Implementar Spring Security + JWT dentro de T3.4 (descartada: amplía demasiado el alcance y requiere su propia spec).
  - Permitir reservas anónimas con `usuario_id` opcional (descartada: requiere cambiar la spec y una nueva migración Liquibase, y se pierde la trazabilidad de la reserva).
  - Leer el usuario de un header `X-Usuario-Id` (descartada: no aporta seguridad real y oculta el carácter provisional del contrato).
- Consecuencias:
  - El contrato se aparta temporalmente de la HU2 ("cliente autenticado"): la identidad es declarada por el cliente y no verificada.
  - Cuando se implemente la autenticación real, `usuarioId` debe salir del body y obtenerse del token; será un cambio de contrato que requiere actualizar spec, plan y tests.
  - No se almacenan credenciales ni datos sensibles: el riesgo se limita a suplantar la identidad de un usuario existente con rol `CLIENTE`.
