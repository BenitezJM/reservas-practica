package com.reservas.practica.reserva;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.reservas.practica.common.exception.GlobalExceptionHandler;
import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.CanchaRepository;
import com.reservas.practica.complejo.Complejo;
import com.reservas.practica.tarifa.TarifaHoraria;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DisponibilidadControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Complejo complejo = new Complejo("Complejo Central", LocalTime.of(9, 0), LocalTime.of(11, 0));
        complejo.setId(1L);
        Cancha cancha = new Cancha(complejo, "Cancha 1", true);
        cancha.setId(1L);

        CanchaRepository canchaRepo = (CanchaRepository) Proxy.newProxyInstance(
                CanchaRepository.class.getClassLoader(),
                new Class<?>[]{CanchaRepository.class},
                (proxy, method, args) -> Long.valueOf(1L).equals(args[0]) ? Optional.of(cancha) : Optional.empty()
        );
        TarifaHorariaRepository tarifaRepo = (TarifaHorariaRepository) Proxy.newProxyInstance(
                TarifaHorariaRepository.class.getClassLoader(),
                new Class<?>[]{TarifaHorariaRepository.class},
                (proxy, method, args) -> Optional.of(new TarifaHoraria(cancha, new BigDecimal("5000.00")))
        );
        ReservaRepository reservaRepo = (ReservaRepository) Proxy.newProxyInstance(
                ReservaRepository.class.getClassLoader(),
                new Class<?>[]{ReservaRepository.class},
                (proxy, method, args) -> List.of()
        );

        DisponibilidadService service = new DisponibilidadService(
                canchaRepo,
                tarifaRepo,
                reservaRepo,
                Clock.fixed(Instant.parse("2026-12-01T08:00:00Z"), ZoneOffset.UTC)
        );

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new DisponibilidadController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/canchas/1/disponibilidad devuelve 200 OK con turnos formateados")
    void debeDevolver200ConTurnos() throws Exception {
        mockMvc.perform(get("/api/v1/canchas/1/disponibilidad").param("fecha", "2026-12-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canchaId").value(1))
                .andExpect(jsonPath("$.fecha").value("2026-12-05"))
                .andExpect(jsonPath("$.turnos.length()").value(2))
                .andExpect(jsonPath("$.turnos[0].horaInicio").value("09:00"))
                .andExpect(jsonPath("$.turnos[0].horaFin").value("10:00"))
                .andExpect(jsonPath("$.turnos[0].precio").value(5000.0))
                .andExpect(jsonPath("$.turnos[0].disponible").value(true));
    }

    @Test
    @DisplayName("GET con fecha pasada devuelve 400 Problem Details")
    void debeDevolver400CuandoFechaPasada() throws Exception {
        mockMvc.perform(get("/api/v1/canchas/1/disponibilidad").param("fecha", "2026-11-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Regla de negocio violada"));
    }

    @Test
    @DisplayName("GET con formato de fecha inválido devuelve 400 Problem Details")
    void debeDevolver400CuandoFormatoFechaInvalido() throws Exception {
        mockMvc.perform(get("/api/v1/canchas/1/disponibilidad").param("fecha", "invalida"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET para cancha inexistente devuelve 404 Problem Details")
    void debeDevolver404CuandoCanchaNoExiste() throws Exception {
        mockMvc.perform(get("/api/v1/canchas/99/disponibilidad").param("fecha", "2026-12-05"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"));
    }
}
