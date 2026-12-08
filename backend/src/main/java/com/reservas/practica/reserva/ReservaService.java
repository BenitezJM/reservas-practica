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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Servicio encargado de crear reservas aplicando las reglas de negocio:
 * R1 (sin solapamiento), R2 (turnos de 60 minutos dentro del horario del complejo),
 * R3 (precio congelado según la última tarifa vigente) y R6 (solo futuro).
 *
 * <p>La identidad del usuario llega en el request como {@code usuarioId} de forma
 * provisional, hasta implementar autenticación real (ver ADR 0005).</p>
 */
@Service
public class ReservaService {

    private static final int DURACION_TURNO_MINUTOS = 60;

    private final ReservaRepository reservaRepository;
    private final CanchaRepository canchaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TarifaHorariaRepository tarifaHorariaRepository;
    private final Clock clock;

    @Autowired
    public ReservaService(
            ReservaRepository reservaRepository,
            CanchaRepository canchaRepository,
            UsuarioRepository usuarioRepository,
            TarifaHorariaRepository tarifaHorariaRepository) {
        this(reservaRepository, canchaRepository, usuarioRepository, tarifaHorariaRepository, Clock.systemUTC());
    }

    ReservaService(
            ReservaRepository reservaRepository,
            CanchaRepository canchaRepository,
            UsuarioRepository usuarioRepository,
            TarifaHorariaRepository tarifaHorariaRepository,
            Clock clock) {
        this.reservaRepository = reservaRepository;
        this.canchaRepository = canchaRepository;
        this.usuarioRepository = usuarioRepository;
        this.tarifaHorariaRepository = tarifaHorariaRepository;
        this.clock = clock;
    }

    @Transactional
    public ReservaResponse crearReserva(CrearReservaRequest request) {
        // Normalizamos a UTC: el contrato y la base de datos trabajan en UTC (ver plan 001, riesgo de zonas horarias).
        OffsetDateTime inicio = request.fechaInicio().withOffsetSameInstant(ZoneOffset.UTC);
        OffsetDateTime fin = request.fechaFin().withOffsetSameInstant(ZoneOffset.UTC);

        validarReglaSoloFuturo(inicio);
        validarReglaTurnoValido(inicio, fin);

        Cancha cancha = buscarCanchaActiva(request.canchaId());
        validarHorarioDelComplejo(inicio, fin, cancha.getComplejo());

        Usuario usuario = buscarUsuarioCliente(request.usuarioId());
        BigDecimal precioFinal = resolverPrecioVigente(cancha.getId());

        validarSinSolapamiento(cancha.getId(), inicio, fin);

        Reserva reserva = new Reserva(cancha, usuario, inicio, fin, EstadoReserva.CONFIRMADA, precioFinal);
        return persistir(reserva);
    }

    /**
     * R6: el horario debe ser estrictamente futuro respecto al momento de la solicitud.
     */
    private void validarReglaSoloFuturo(OffsetDateTime inicio) {
        if (!inicio.isAfter(OffsetDateTime.now(clock))) {
            throw new ReglaNegocioException("No se puede reservar un turno en el pasado");
        }
    }

    /**
     * R2 (parte 1): duración exacta de 60 minutos y comienzo en hora en punto.
     */
    private void validarReglaTurnoValido(OffsetDateTime inicio, OffsetDateTime fin) {
        if (!fin.isEqual(inicio.plusMinutes(DURACION_TURNO_MINUTOS))) {
            throw new ReglaNegocioException("La reserva debe durar exactamente 60 minutos");
        }
        if (inicio.getMinute() != 0 || inicio.getSecond() != 0 || inicio.getNano() != 0) {
            throw new ReglaNegocioException("El turno debe iniciar en una hora en punto");
        }
    }

    private Cancha buscarCanchaActiva(Long canchaId) {
        return canchaRepository.findByIdWithComplejo(canchaId)
                .filter(Cancha::isActiva)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cancha con id " + canchaId + " no encontrada"));
    }

    /**
     * R2 (parte 2): el turno completo debe caer dentro del horario de apertura y cierre del complejo.
     * Se comparan {@link LocalDateTime} para detectar correctamente turnos que cruzan la medianoche.
     */
    private void validarHorarioDelComplejo(OffsetDateTime inicio, OffsetDateTime fin, Complejo complejo) {
        LocalDateTime inicioLocal = inicio.toLocalDateTime();
        LocalDateTime finLocal = fin.toLocalDateTime();
        LocalDateTime apertura = inicioLocal.toLocalDate().atTime(complejo.getHoraApertura());
        LocalDateTime cierre = inicioLocal.toLocalDate().atTime(complejo.getHoraCierre());

        if (inicioLocal.isBefore(apertura) || finLocal.isAfter(cierre)) {
            throw new ReglaNegocioException("El turno solicitado está fuera del horario de atención del complejo");
        }
    }

    private Usuario buscarUsuarioCliente(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario con id " + usuarioId + " no encontrado"));

        if (usuario.getRol() != RolUsuario.CLIENTE) {
            throw new ReglaNegocioException("El usuario con id " + usuarioId + " no tiene rol CLIENTE");
        }
        return usuario;
    }

    /**
     * R3: el precio se toma de la última tarifa dada de alta para la cancha y queda congelado en la reserva.
     */
    private BigDecimal resolverPrecioVigente(Long canchaId) {
        return tarifaHorariaRepository.findFirstByCanchaIdOrderByCreadaEnDescIdDesc(canchaId)
                .map(TarifaHoraria::getPrecio)
                .orElseThrow(() -> new ReglaNegocioException(
                        "La cancha con id " + canchaId + " no tiene tarifa horaria configurada"
                ));
    }

    /**
     * R1: se valida en aplicación para responder un 409 claro en el caso normal.
     * La garantía definitiva ante concurrencia la impone la exclusion constraint de PostgreSQL.
     */
    private void validarSinSolapamiento(Long canchaId, OffsetDateTime inicio, OffsetDateTime fin) {
        List<Reserva> solapadas = reservaRepository.findReservasActivasEnRango(canchaId, inicio, fin);
        if (!solapadas.isEmpty()) {
            throw new ReservaSolapadaException("El turno solicitado ya se encuentra reservado por otra reserva activa");
        }
    }

    private ReservaResponse persistir(Reserva reserva) {
        try {
            Reserva guardada = reservaRepository.saveAndFlush(reserva);
            return ReservaResponse.fromEntity(guardada);
        } catch (DataIntegrityViolationException ex) {
            if (esViolacionDeSolapamiento(ex)) {
                throw new ReservaSolapadaException(
                        "El turno solicitado ya se encuentra reservado por otra reserva activa"
                );
            }
            throw ex;
        }
    }

    private boolean esViolacionDeSolapamiento(Throwable ex) {
        Throwable causa = ex;
        while (causa != null) {
            String mensaje = causa.getMessage();
            if (mensaje != null && mensaje.toLowerCase().contains("no_solapar_reservas_activas")) {
                return true;
            }
            causa = causa.getCause();
        }
        return false;
    }
}
