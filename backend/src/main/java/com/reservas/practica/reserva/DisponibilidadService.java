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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Servicio encargado de calcular los turnos disponibles y ocupados de una cancha
 * para una fecha determinada, aplicando las reglas R2 (turnos de 60 min dentro
 * del horario del complejo) y R6 (sin fechas/horarios en el pasado).
 */
@Service
public class DisponibilidadService {

    private static final int DURACION_TURNO_MINUTOS = 60;

    private final CanchaRepository canchaRepository;
    private final TarifaHorariaRepository tarifaHorariaRepository;
    private final ReservaRepository reservaRepository;
    private final Clock clock;

    @Autowired
    public DisponibilidadService(
            CanchaRepository canchaRepository,
            TarifaHorariaRepository tarifaHorariaRepository,
            ReservaRepository reservaRepository) {
        this(canchaRepository, tarifaHorariaRepository, reservaRepository, Clock.systemUTC());
    }

    DisponibilidadService(
            CanchaRepository canchaRepository,
            TarifaHorariaRepository tarifaHorariaRepository,
            ReservaRepository reservaRepository,
            Clock clock) {
        this.canchaRepository = canchaRepository;
        this.tarifaHorariaRepository = tarifaHorariaRepository;
        this.reservaRepository = reservaRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DisponibilidadResponse consultarDisponibilidad(Long canchaId, LocalDate fecha) {
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        LocalDate hoyUtc = ahora.toLocalDate();

        if (fecha.isBefore(hoyUtc)) {
            throw new ReglaNegocioException("No se puede consultar disponibilidad para una fecha pasada");
        }

        Cancha cancha = canchaRepository.findByIdWithComplejo(canchaId)
                .filter(c -> c.isActiva() && c.getComplejo().isActivo())
                .orElseThrow(() -> new RecursoNoEncontradoException("Cancha con id " + canchaId + " no encontrada"));

        BigDecimal precio = tarifaHorariaRepository.findFirstByCanchaIdOrderByCreadaEnDescIdDesc(canchaId)
                .map(TarifaHoraria::getPrecio)
                .orElseThrow(() -> new ReglaNegocioException(
                        "La cancha con id " + canchaId + " no tiene tarifa horaria configurada"
                ));

        Complejo complejo = cancha.getComplejo();
        LocalDateTime inicioJornada = fecha.atTime(complejo.getHoraApertura());
        LocalDateTime finJornada = fecha.atTime(complejo.getHoraCierre());

        if (!inicioJornada.plusMinutes(DURACION_TURNO_MINUTOS).isAfter(finJornada)) {
            List<Reserva> reservasActivas = reservaRepository.findReservasActivasEnRango(
                    canchaId,
                    inicioJornada.atOffset(ZoneOffset.UTC),
                    finJornada.atOffset(ZoneOffset.UTC)
            );
            List<TurnoDto> turnos = generarTurnos(inicioJornada, finJornada, precio, reservasActivas, ahora);
            return new DisponibilidadResponse(canchaId, fecha, turnos);
        }

        return new DisponibilidadResponse(canchaId, fecha, List.of());
    }

    private List<TurnoDto> generarTurnos(
            LocalDateTime inicioJornada,
            LocalDateTime finJornada,
            BigDecimal precio,
            List<Reserva> reservasActivas,
            OffsetDateTime ahora) {

        List<TurnoDto> turnos = new ArrayList<>();
        LocalDateTime slotInicio = inicioJornada;

        while (!slotInicio.plusMinutes(DURACION_TURNO_MINUTOS).isAfter(finJornada)) {
            LocalDateTime slotFin = slotInicio.plusMinutes(DURACION_TURNO_MINUTOS);
            OffsetDateTime slotInicioUtc = slotInicio.atOffset(ZoneOffset.UTC);
            OffsetDateTime slotFinUtc = slotFin.atOffset(ZoneOffset.UTC);

            boolean enElPasado = !slotInicioUtc.isAfter(ahora);
            boolean ocupado = reservasActivas.stream()
                    .anyMatch(r -> seSolapa(r, slotInicioUtc, slotFinUtc));

            turnos.add(new TurnoDto(
                    slotInicio.toLocalTime(),
                    slotFin.toLocalTime(),
                    precio,
                    !enElPasado && !ocupado
            ));

            slotInicio = slotFin;
        }

        return turnos;
    }

    private boolean seSolapa(Reserva reserva, OffsetDateTime slotInicio, OffsetDateTime slotFin) {
        return reserva.getFechaInicio().isBefore(slotFin) && reserva.getFechaFin().isAfter(slotInicio);
    }
}
