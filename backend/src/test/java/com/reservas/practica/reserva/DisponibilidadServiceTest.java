package com.reservas.practica.reserva;

import com.reservas.practica.common.exception.RecursoNoEncontradoException;
import com.reservas.practica.common.exception.ReglaNegocioException;
import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.CanchaRepository;
import com.reservas.practica.complejo.Complejo;
import com.reservas.practica.reserva.dto.DisponibilidadResponse;
import com.reservas.practica.reserva.dto.TurnoDto;
import com.reservas.practica.tarifa.TarifaHoraria;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DisponibilidadServiceTest {

    private static final Clock RELOJ_FIJO =
            Clock.fixed(Instant.parse("2026-12-01T10:30:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("CA1.1: Genera turnos de 60 minutos dentro del horario del complejo para una fecha futura")
    void debeGenerarTurnosDisponiblesParaFechaFutura() {
        Cancha cancha = crearCancha(1L, LocalTime.of(9, 0), LocalTime.of(12, 0), true);
        DisponibilidadService service = crearService(
                Optional.of(cancha),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of()
        );

        DisponibilidadResponse response = service.consultarDisponibilidad(1L, LocalDate.of(2026, 12, 5));

        assertThat(response.canchaId()).isEqualTo(1L);
        assertThat(response.fecha()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(response.turnos()).containsExactly(
                new TurnoDto(LocalTime.of(9, 0), LocalTime.of(10, 0), new BigDecimal("5000.00"), true),
                new TurnoDto(LocalTime.of(10, 0), LocalTime.of(11, 0), new BigDecimal("5000.00"), true),
                new TurnoDto(LocalTime.of(11, 0), LocalTime.of(12, 0), new BigDecimal("5000.00"), true)
        );
    }

    @Test
    @DisplayName("CA1.2: Marca como no disponible el turno que tiene una reserva activa")
    void debeMarcarTurnoOcupadoComoNoDisponible() {
        Cancha cancha = crearCancha(1L, LocalTime.of(9, 0), LocalTime.of(12, 0), true);
        Usuario usuario = new Usuario("cliente@test.com", "Cliente Test", RolUsuario.CLIENTE);
        Reserva reserva = new Reserva(
                cancha,
                usuario,
                OffsetDateTime.of(2026, 12, 5, 10, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2026, 12, 5, 11, 0, 0, 0, ZoneOffset.UTC),
                EstadoReserva.CONFIRMADA,
                new BigDecimal("5000.00")
        );

        DisponibilidadService service = crearService(
                Optional.of(cancha),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of(reserva)
        );

        DisponibilidadResponse response = service.consultarDisponibilidad(1L, LocalDate.of(2026, 12, 5));

        assertThat(response.turnos()).hasSize(3);
        assertThat(response.turnos().get(0).disponible()).isTrue();
        assertThat(response.turnos().get(1).disponible()).isFalse();
        assertThat(response.turnos().get(2).disponible()).isTrue();
    }

    @Test
    @DisplayName("CA1.3 / R6: Lanza ReglaNegocioException cuando la fecha es anterior a hoy")
    void debeRechazarFechaPasada() {
        Cancha cancha = crearCancha(1L, LocalTime.of(9, 0), LocalTime.of(12, 0), true);
        DisponibilidadService service = crearService(
                Optional.of(cancha),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of()
        );

        assertThatThrownBy(() -> service.consultarDisponibilidad(1L, LocalDate.of(2026, 11, 30)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("fecha pasada");
    }

    @Test
    @DisplayName("R6: En el día actual, marca como no disponibles los turnos cuyo inicio ya pasó")
    void debeMarcarComoNoDisponiblesLosTurnosPasadosDelDiaActual() {
        Cancha cancha = crearCancha(1L, LocalTime.of(9, 0), LocalTime.of(13, 0), true);
        DisponibilidadService service = crearService(
                Optional.of(cancha),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of()
        );

        // RELOJ_FIJO está en 2026-12-01T10:30:00Z
        DisponibilidadResponse response = service.consultarDisponibilidad(1L, LocalDate.of(2026, 12, 1));

        assertThat(response.turnos()).containsExactly(
                new TurnoDto(LocalTime.of(9, 0), LocalTime.of(10, 0), new BigDecimal("5000.00"), false),
                new TurnoDto(LocalTime.of(10, 0), LocalTime.of(11, 0), new BigDecimal("5000.00"), false),
                new TurnoDto(LocalTime.of(11, 0), LocalTime.of(12, 0), new BigDecimal("5000.00"), true),
                new TurnoDto(LocalTime.of(12, 0), LocalTime.of(13, 0), new BigDecimal("5000.00"), true)
        );
    }

    @Test
    @DisplayName("Lanza RecursoNoEncontradoException cuando la cancha no existe")
    void debeLanzar404CuandoCanchaNoExiste() {
        DisponibilidadService service = crearService(Optional.empty(), Optional.empty(), List.of());

        assertThatThrownBy(() -> service.consultarDisponibilidad(99L, LocalDate.of(2026, 12, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("Lanza RecursoNoEncontradoException cuando la cancha está inactiva")
    void debeLanzar404CuandoCanchaEstaInactiva() {
        Cancha canchaInactiva = crearCancha(2L, LocalTime.of(9, 0), LocalTime.of(12, 0), false);
        DisponibilidadService service = crearService(
                Optional.of(canchaInactiva),
                Optional.of(new TarifaHoraria(canchaInactiva, new BigDecimal("5000.00"))),
                List.of()
        );

        assertThatThrownBy(() -> service.consultarDisponibilidad(2L, LocalDate.of(2026, 12, 5)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Devuelve lista vacía si el horario del complejo es menor a 60 minutos")
    void debeDevolverListaVaciaSiComplejoCerrado() {
        Cancha cancha = crearCancha(1L, LocalTime.of(10, 0), LocalTime.of(10, 0), true);
        DisponibilidadService service = crearService(
                Optional.of(cancha),
                Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00"))),
                List.of()
        );

        DisponibilidadResponse response = service.consultarDisponibilidad(1L, LocalDate.of(2026, 12, 5));

        assertThat(response.turnos()).isEmpty();
    }

    @Test
    @DisplayName("Lanza ReglaNegocioException si la cancha no tiene tarifa configurada")
    void debeFallarSiNoHayTarifa() {
        Cancha cancha = crearCancha(1L, LocalTime.of(9, 0), LocalTime.of(12, 0), true);
        DisponibilidadService service = crearService(Optional.of(cancha), Optional.empty(), List.of());

        assertThatThrownBy(() -> service.consultarDisponibilidad(1L, LocalDate.of(2026, 12, 5)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("tarifa");
    }

    // ── Helpers locales ─────────────────────────────────────────────────────

    private Cancha crearCancha(Long id, LocalTime apertura, LocalTime cierre, boolean activa) {
        Complejo complejo = new Complejo("Complejo Central", apertura, cierre);
        complejo.setId(1L);
        Cancha cancha = new Cancha(complejo, "Cancha " + id, activa);
        cancha.setId(id);
        return cancha;
    }

    private DisponibilidadService crearService(
            Optional<Cancha> canchaOpt,
            Optional<TarifaHoraria> tarifaOpt,
            List<Reserva> reservas) {

        CanchaRepository canchaRepo = (CanchaRepository) Proxy.newProxyInstance(
                CanchaRepository.class.getClassLoader(),
                new Class<?>[]{CanchaRepository.class},
                (proxy, method, args) -> {
                    if ("findByIdWithComplejo".equals(method.getName())) {
                        return canchaOpt;
                    }
                    throw new UnsupportedOperationException("Método no esperado: " + method.getName());
                }
        );

        TarifaHorariaRepository tarifaRepo = (TarifaHorariaRepository) Proxy.newProxyInstance(
                TarifaHorariaRepository.class.getClassLoader(),
                new Class<?>[]{TarifaHorariaRepository.class},
                (proxy, method, args) -> {
                    if ("findFirstByCanchaIdOrderByCreadaEnDescIdDesc".equals(method.getName())) {
                        return tarifaOpt;
                    }
                    throw new UnsupportedOperationException("Método no esperado: " + method.getName());
                }
        );

        ReservaRepository reservaRepo = (ReservaRepository) Proxy.newProxyInstance(
                ReservaRepository.class.getClassLoader(),
                new Class<?>[]{ReservaRepository.class},
                (proxy, method, args) -> {
                    if ("findReservasActivasEnRango".equals(method.getName())) {
                        return reservas;
                    }
                    throw new UnsupportedOperationException("Método no esperado: " + method.getName());
                }
        );

        return new DisponibilidadService(canchaRepo, tarifaRepo, reservaRepo, RELOJ_FIJO);
    }
}
