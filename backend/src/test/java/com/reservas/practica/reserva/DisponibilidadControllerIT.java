package com.reservas.practica.reserva;

import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.CanchaRepository;
import com.reservas.practica.tarifa.TarifaHoraria;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import com.reservas.practica.usuario.Usuario;
import com.reservas.practica.usuario.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class DisponibilidadControllerIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CanchaRepository canchaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ReservaRepository reservaRepository;

    @Autowired
    private TarifaHorariaRepository tarifaHorariaRepository;

    private final List<Long> tarifasCreadasIds = new ArrayList<>();

    @AfterEach
    void limpiarDatosPrueba() {
        reservaRepository.deleteAll();
        if (!tarifasCreadasIds.isEmpty()) {
            tarifaHorariaRepository.deleteAllById(tarifasCreadasIds);
            tarifasCreadasIds.clear();
        }
    }

    @Test
    @DisplayName("GET disponibilidad devuelve 15 turnos (08:00-23:00) y marca los ocupados con reserva activa")
    void debeConsultarDisponibilidadContraPostgresReal() throws Exception {
        Cancha cancha = canchaRepository.findAll().stream()
                .filter(Cancha::isActiva)
                .findFirst()
                .orElseThrow();
        Usuario usuario = usuarioRepository.findByEmail("cliente@test.com").orElseThrow();

        LocalDate fechaFutura = LocalDate.now(ZoneOffset.UTC).plusDays(7);

        // Reserva CONFIRMADA de 10:00 a 11:00 -> debe marcar el turno 10:00-11:00 como no disponible
        reservaRepository.save(new Reserva(
                cancha,
                usuario,
                fechaFutura.atTime(10, 0).atOffset(ZoneOffset.UTC),
                fechaFutura.atTime(11, 0).atOffset(ZoneOffset.UTC),
                EstadoReserva.CONFIRMADA,
                new BigDecimal("5000.00")
        ));

        // Reserva CANCELADA de 12:00 a 13:00 -> no debe bloquear el turno
        reservaRepository.save(new Reserva(
                cancha,
                usuario,
                fechaFutura.atTime(12, 0).atOffset(ZoneOffset.UTC),
                fechaFutura.atTime(13, 0).atOffset(ZoneOffset.UTC),
                EstadoReserva.CANCELADA,
                new BigDecimal("5000.00")
        ));

        mockMvc.perform(get("/api/v1/canchas/{canchaId}/disponibilidad", cancha.getId())
                        .param("fecha", fechaFutura.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canchaId").value(cancha.getId()))
                .andExpect(jsonPath("$.fecha").value(fechaFutura.toString()))
                .andExpect(jsonPath("$.turnos.length()").value(15))
                .andExpect(jsonPath("$.turnos[0].horaInicio").value("08:00"))
                .andExpect(jsonPath("$.turnos[0].horaFin").value("09:00"))
                .andExpect(jsonPath("$.turnos[0].disponible").value(true))
                // 10:00 - 11:00 es el índice 2 (08:00=0, 09:00=1, 10:00=2)
                .andExpect(jsonPath("$.turnos[2].horaInicio").value("10:00"))
                .andExpect(jsonPath("$.turnos[2].disponible").value(false))
                // 12:00 - 13:00 es el índice 4 -> sigue disponible porque la reserva está CANCELADA
                .andExpect(jsonPath("$.turnos[4].horaInicio").value("12:00"))
                .andExpect(jsonPath("$.turnos[4].disponible").value(true));
    }

    @Test
    @DisplayName("GET disponibilidad con fecha pasada devuelve 400 Problem Details")
    void debeDevolver400ParaFechaPasada() throws Exception {
        Cancha cancha = canchaRepository.findAll().stream().findFirst().orElseThrow();
        LocalDate ayer = LocalDate.now(ZoneOffset.UTC).minusDays(1);

        mockMvc.perform(get("/api/v1/canchas/{canchaId}/disponibilidad", cancha.getId())
                        .param("fecha", ayer.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Regla de negocio violada"));
    }

    @Test
    @DisplayName("GET disponibilidad para cancha inexistente devuelve 404 Problem Details")
    void debeDevolver404ParaCanchaInexistente() throws Exception {
        LocalDate fechaFutura = LocalDate.now(ZoneOffset.UTC).plusDays(7);

        mockMvc.perform(get("/api/v1/canchas/999999/disponibilidad")
                        .param("fecha", fechaFutura.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"));
    }

    @Test
    @DisplayName("Si una cancha tiene varias tarifas, utiliza la última dada de alta")
    void debeUsarUltimaTarifaDadaDeAlta() throws Exception {
        Cancha cancha = canchaRepository.findAll().stream()
                .filter(Cancha::isActiva)
                .findFirst()
                .orElseThrow();
        LocalDate fechaFutura = LocalDate.now(ZoneOffset.UTC).plusDays(7);

        TarifaHoraria nuevaTarifa = new TarifaHoraria(cancha, new BigDecimal("7500.00"));
        nuevaTarifa.setCreadaEn(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(1));
        tarifasCreadasIds.add(tarifaHorariaRepository.save(nuevaTarifa).getId());

        mockMvc.perform(get("/api/v1/canchas/{canchaId}/disponibilidad", cancha.getId())
                        .param("fecha", fechaFutura.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turnos[0].precio").value(7500.0));
    }
}
