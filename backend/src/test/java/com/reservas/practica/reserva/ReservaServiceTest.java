package com.reservas.practica.reserva;

import com.reservas.practica.common.exception.RecursoNoEncontradoException;
import com.reservas.practica.common.exception.ReglaNegocioException;
import com.reservas.practica.common.exception.ReservaSolapadaException;
import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.CanchaRepository;
import com.reservas.practica.complejo.Complejo;
import com.reservas.practica.reserva.dto.CrearReservaRequest;
import com.reservas.practica.reserva.dto.ReservaResponse;
import com.reservas.practica.tarifa.TarifaHoraria;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;
import com.reservas.practica.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservaServiceTest {

    private static final Clock RELOJ_FIJO =
            Clock.fixed(Instant.parse("2026-12-01T10:30:00Z"), ZoneOffset.UTC);

    private static final OffsetDateTime INICIO_VALIDO =
            OffsetDateTime.of(2026, 12, 5, 9, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime FIN_VALIDO =
            OffsetDateTime.of(2026, 12, 5, 10, 0, 0, 0, ZoneOffset.UTC);

    @Test
    @DisplayName("Crea la reserva en estado CONFIRMADA con el precio congelado de la tarifa vigente (R3)")
    void debeCrearReservaConfirmadaConLaTarifaVigente() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.of(usuario),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                null
        );

        ReservaResponse response = resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE));

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.canchaId()).isEqualTo(1L);
        assertThat(response.usuarioId()).isEqualTo(2L);
        assertThat(response.estado()).isEqualTo(EstadoReserva.CONFIRMADA);
        assertThat(response.precioFinal()).isEqualByComparingTo("5000.00");
        assertThat(response.fechaInicio()).isEqualTo(INICIO_VALIDO);
        assertThat(response.fechaFin()).isEqualTo(FIN_VALIDO);

        assertThat(resultado.guardada().get()).isNotNull();
        assertThat(resultado.guardada().get().getPrecioFinal()).isEqualByComparingTo("5000.00");
        assertThat(resultado.guardada().get().getEstado()).isEqualTo(EstadoReserva.CONFIRMADA);
    }

    @Test
    @DisplayName("Normaliza las fechas a UTC antes de persistir")
    void debeNormalizarFechasAUtc() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.of(usuario),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                null
        );

        OffsetDateTime inicioConOffset = OffsetDateTime.of(2026, 12, 5, 6, 0, 0, 0, ZoneOffset.ofHours(-3));
        OffsetDateTime finConOffset = OffsetDateTime.of(2026, 12, 5, 7, 0, 0, 0, ZoneOffset.ofHours(-3));

        resultado.service().crearReserva(new CrearReservaRequest(1L, inicioConOffset, finConOffset), crearUsuario(2L, RolUsuario.CLIENTE));

        Reserva guardada = resultado.guardada().get();
        assertThat(guardada.getFechaInicio()).isEqualTo(INICIO_VALIDO);
        assertThat(guardada.getFechaInicio().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(guardada.getFechaFin()).isEqualTo(FIN_VALIDO);
    }

    @Test
    @DisplayName("R6: rechaza reservar un horario en el pasado")
    void debeRechazarReservaEnElPasado() {
        Resultado resultado = servicioConTarifaValida();
        OffsetDateTime inicioPasado = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, inicioPasado, inicioPasado.plusMinutes(60)), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("pasado");
    }

    @Test
    @DisplayName("R2: rechaza una duración distinta a 60 minutos")
    void debeRechazarDuracionDistintaDe60Minutos() {
        Resultado resultado = servicioConTarifaValida();

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, INICIO_VALIDO.plusMinutes(90)), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("60 minutos");
    }

    @Test
    @DisplayName("R2: rechaza un turno que no comienza en hora en punto")
    void debeRechazarInicioQueNoEsHoraEnPunto() {
        Resultado resultado = servicioConTarifaValida();
        OffsetDateTime inicioMediaHora = OffsetDateTime.of(2026, 12, 5, 9, 30, 0, 0, ZoneOffset.UTC);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, inicioMediaHora, inicioMediaHora.plusMinutes(60)), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("hora en punto");
    }

    @Test
    @DisplayName("R2: rechaza un turno fuera del horario de apertura del complejo")
    void debeRechazarTurnoFueraDelHorarioDelComplejo() {
        Resultado resultado = servicioConTarifaValida();
        OffsetDateTime inicioAntesDeApertura = OffsetDateTime.of(2026, 12, 5, 7, 0, 0, 0, ZoneOffset.UTC);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, inicioAntesDeApertura, inicioAntesDeApertura.plusMinutes(60)), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("fuera del horario");
    }

    @Test
    @DisplayName("R2: rechaza un turno que cruza la medianoche")
    void debeRechazarTurnoQueCruzaMedianoche() {
        Resultado resultado = servicioConTarifaValida();
        OffsetDateTime inicioUltimoTurno = OffsetDateTime.of(2026, 12, 5, 23, 0, 0, 0, ZoneOffset.UTC);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, inicioUltimoTurno, inicioUltimoTurno.plusMinutes(60)), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("fuera del horario");
    }

    @Test
    @DisplayName("Rechaza una cancha inexistente con 404")
    void debeRechazarCanchaInexistente() {
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        Resultado resultado = crearService(
                Optional.empty(), Optional.of(usuario), Optional.empty(), List.of(), null);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(99L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("Rechaza una cancha inactiva con 404")
    void debeRechazarCanchaInactiva() {
        Cancha canchaInactiva = crearCancha(1L, 8, 23, false);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        Resultado resultado = crearService(
                Optional.of(canchaInactiva), Optional.of(usuario), Optional.empty(), List.of(), null);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Rechaza un usuario inexistente con 404")
    void debeRechazarUsuarioInexistente() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.empty(),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                null
        );

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), null))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("Usuario no encontrado");
    }

    @Test
    @DisplayName("Rechaza un usuario que no tiene rol CLIENTE")
    void debeRechazarUsuarioQueNoEsCliente() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario admin = crearUsuario(3L, RolUsuario.ADMIN);
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.of(admin),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                null
        );

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(3L, RolUsuario.ADMIN)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("CLIENTE");
    }

    @Test
    @DisplayName("Rechaza una cancha sin tarifa configurada")
    void debeRechazarCanchaSinTarifa() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        Resultado resultado = crearService(
                Optional.of(cancha), Optional.of(usuario), Optional.empty(), List.of(), null);

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("tarifa");
    }

    @Test
    @DisplayName("R1: rechaza un turno que se solapa con una reserva activa")
    void debeRechazarSolapamientoConReservaActiva() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        Usuario otroCliente = crearUsuario(4L, RolUsuario.CLIENTE);
        Reserva existente = new Reserva(
                cancha,
                otroCliente,
                INICIO_VALIDO,
                FIN_VALIDO,
                EstadoReserva.CONFIRMADA,
                new BigDecimal("5000.00")
        );
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.of(usuario),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(existente),
                null
        );

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReservaSolapadaException.class)
                .hasMessageContaining("reservado");

        assertThat(resultado.guardada().get()).isNull();
    }

    @Test
    @DisplayName("R1: traduce la violación de la exclusion constraint de PostgreSQL en 409")
    void debeTraducirViolacionDeExclusionConstraint() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        var causa = new RuntimeException(
                "ERROR: conflicting key value violates exclusion constraint \"no_solapar_reservas_activas\"");
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.of(usuario),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                new DataIntegrityViolationException("could not execute statement", causa)
        );

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(ReservaSolapadaException.class)
                .hasMessageContaining("reservado");
    }

    @Test
    @DisplayName("Relanza otras violaciones de integridad para que el handler global las procese")
    void debeRelanzarOtrasViolacionesDeIntegridad() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        var causa = new RuntimeException("ERROR: duplicate key value violates unique constraint \"usuario_email_key\"");
        Resultado resultado = crearService(
                Optional.of(cancha),
                Optional.of(usuario),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                new DataIntegrityViolationException("could not execute statement", causa)
        );

        assertThatThrownBy(() -> resultado.service().crearReserva(new CrearReservaRequest(1L, INICIO_VALIDO, FIN_VALIDO), crearUsuario(2L, RolUsuario.CLIENTE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ── Helpers locales ─────────────────────────────────────────────────────

    private record Resultado(ReservaService service, AtomicReference<Reserva> guardada) {
    }

    private Resultado servicioConTarifaValida() {
        Cancha cancha = crearCancha(1L, 8, 23, true);
        Usuario usuario = crearUsuario(2L, RolUsuario.CLIENTE);
        return crearService(
                Optional.of(cancha),
                Optional.of(usuario),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(),
                null
        );
    }

    private Cancha crearCancha(Long id, int horaApertura, int horaCierre, boolean activa) {
        Complejo complejo = new Complejo("Complejo Central", LocalTime.of(horaApertura, 0), LocalTime.of(horaCierre, 0));
        complejo.setId(1L);
        Cancha cancha = new Cancha(complejo, "Cancha " + id, activa);
        cancha.setId(id);
        return cancha;
    }

    private Usuario crearUsuario(Long id, RolUsuario rol) {
        Usuario usuario = new Usuario("usuario" + id + "@test.com", "Usuario " + id, rol);
        usuario.setId(id);
        return usuario;
    }

    private Resultado crearService(
            Optional<Cancha> canchaOpt,
            Optional<Usuario> usuarioOpt,
            Optional<TarifaHoraria> tarifaOpt,
            List<Reserva> reservasActivas,
            RuntimeException errorAlGuardar) {

        AtomicReference<Reserva> guardada = new AtomicReference<>();

        CanchaRepository canchaRepo = proxy(CanchaRepository.class, (proxy, method, args) -> {
            if ("findByIdWithComplejo".equals(method.getName())) {
                return canchaOpt;
            }
            throw new UnsupportedOperationException("Método no esperado: " + method.getName());
        });

        UsuarioRepository usuarioRepo = proxy(UsuarioRepository.class, (proxy, method, args) -> {
            if ("findById".equals(method.getName())) {
                return usuarioOpt;
            }
            throw new UnsupportedOperationException("Método no esperado: " + method.getName());
        });

        TarifaHorariaRepository tarifaRepo = proxy(TarifaHorariaRepository.class, (proxy, method, args) -> {
            if ("findFirstByCanchaIdOrderByCreadaEnDescIdDesc".equals(method.getName())) {
                return tarifaOpt;
            }
            throw new UnsupportedOperationException("Método no esperado: " + method.getName());
        });

        ReservaRepository reservaRepo = proxy(ReservaRepository.class, (proxy, method, args) -> {
            if ("findReservasActivasEnRango".equals(method.getName())) {
                return reservasActivas;
            }
            if ("saveAndFlush".equals(method.getName())) {
                if (errorAlGuardar != null) {
                    throw errorAlGuardar;
                }
                Reserva reserva = (Reserva) args[0];
                reserva.setId(100L);
                reserva.setCreadaEn(OffsetDateTime.now(RELOJ_FIJO));
                guardada.set(reserva);
                return reserva;
            }
            throw new UnsupportedOperationException("Método no esperado: " + method.getName());
        });

        ReservaService service = new ReservaService(reservaRepo, canchaRepo, usuarioRepo, tarifaRepo, RELOJ_FIJO);
        return new Resultado(service, guardada);
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> tipo, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[]{tipo}, handler);
    }
}
