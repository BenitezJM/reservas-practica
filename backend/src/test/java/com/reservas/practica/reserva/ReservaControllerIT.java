package com.reservas.practica.reserva;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.CanchaRepository;
import com.reservas.practica.reserva.dto.ReservaResponse;
import com.reservas.practica.security.JwtService;
import com.reservas.practica.tarifa.TarifaHoraria;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;
import com.reservas.practica.usuario.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ReservaControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CanchaRepository canchaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ReservaRepository reservaRepository;

    @Autowired
    private TarifaHorariaRepository tarifaHorariaRepository;

    @Autowired
    private JwtService jwtService;

    private final List<Long> tarifasCreadasIds = new ArrayList<>();
    private final List<Long> usuariosCreadosIds = new ArrayList<>();

    @AfterEach
    void limpiarDatosPrueba() {
        reservaRepository.deleteAll();
        if (!tarifasCreadasIds.isEmpty()) {
            tarifaHorariaRepository.deleteAllById(tarifasCreadasIds);
            tarifasCreadasIds.clear();
        }
        if (!usuariosCreadosIds.isEmpty()) {
            usuarioRepository.deleteAllById(usuariosCreadosIds);
            usuariosCreadosIds.clear();
        }
    }

    @Test
    @DisplayName("POST /reservas crea la reserva en estado CONFIRMADA y congela el precio (201)")
    void debeCrearReservaExitosa() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario usuario = clienteDePrueba();
        OffsetDateTime inicio = enFechaFutura(9);

        MvcResult result = mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), inicio)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.canchaId").value(cancha.getId()))
                .andExpect(jsonPath("$.usuarioId").value(usuario.getId()))
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"))
                .andExpect(jsonPath("$.precioFinal").value(5000.0))
                .andReturn();

        ReservaResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), ReservaResponse.class);

        assertThat(response.id()).isNotNull();
        assertThat(response.fechaInicio()).isEqualTo(inicio);
        assertThat(response.fechaFin()).isEqualTo(inicio.plusHours(1));
        assertThat(response.creadaEn()).isNotNull();
        assertThat(reservaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /reservas con un turno ya reservado devuelve 409 Problem Details")
    void debeRechazarTurnoOcupadoCon409() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario usuario = clienteDePrueba();
        OffsetDateTime inicio = enFechaFutura(10);

        reservaRepository.save(new Reserva(
                cancha, usuario, inicio, inicio.plusHours(1), EstadoReserva.CONFIRMADA, new BigDecimal("5000.00")));

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), inicio)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Reserva solapada"))
                .andExpect(jsonPath("$.instance").value("/api/v1/reservas"));

        assertThat(reservaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /reservas con duración distinta a 60 minutos devuelve 400")
    void debeRechazarDuracionInvalida() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario usuario = clienteDePrueba();
        OffsetDateTime inicio = enFechaFutura(9);

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), inicio, inicio.plusMinutes(90))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Regla de negocio violada"));

        assertThat(reservaRepository.count()).isZero();
    }

    @Test
    @DisplayName("POST /reservas fuera del horario del complejo devuelve 400")
    void debeRechazarFueraDeHorario() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario usuario = clienteDePrueba();
        OffsetDateTime inicio = enFechaFutura(7);

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), inicio)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(reservaRepository.count()).isZero();
    }

    @Test
    @DisplayName("POST /reservas en el pasado devuelve 400")
    void debeRechazarReservaEnElPasado() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario usuario = clienteDePrueba();
        OffsetDateTime inicio = LocalDate.now(ZoneOffset.UTC).minusDays(1).atTime(9, 0).atOffset(ZoneOffset.UTC);

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), inicio)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(reservaRepository.count()).isZero();
    }

    @Test
    @DisplayName("POST /reservas con cancha inexistente devuelve 404")
    void debeRechazarCanchaInexistente() throws Exception {
        Usuario usuario = clienteDePrueba();

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(999_999L, enFechaFutura(9))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"));
    }

    @Test
    @DisplayName("POST /reservas sin token devuelve 401")
    void debeRechazarSolicitudSinToken() throws Exception {
        Cancha cancha = canchaFutbol5();

        mockMvc.perform(post("/api/v1/reservas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), enFechaFutura(9))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("POST /reservas con usuario sin rol CLIENTE devuelve 400")
    void debeRechazarUsuarioQueNoEsCliente() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario admin = usuarioRepository.save(
                new Usuario("admin-temporal@test.com", "Admin Temporal", RolUsuario.ADMIN, "hash-test"));
        usuariosCreadosIds.add(admin.getId());

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), enFechaFutura(9))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(reservaRepository.count()).isZero();
    }

    @Test
    @DisplayName("El precio de una reserva no cambia cuando se crea una tarifa nueva (R3)")
    void debeCongelarElPrecioDeLaReserva() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario usuario = clienteDePrueba();

        MvcResult primera = mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), enFechaFutura(9))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioFinal").value(5000.0))
                .andReturn();
        Long primeraReservaId = objectMapper.readValue(
                primera.getResponse().getContentAsString(), ReservaResponse.class).id();

        TarifaHoraria nuevaTarifa = new TarifaHoraria(cancha, new BigDecimal("7500.00"));
        nuevaTarifa.setCreadaEn(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(1));
        tarifasCreadasIds.add(tarifaHorariaRepository.save(nuevaTarifa).getId());

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", bearer(usuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(cancha.getId(), enFechaFutura(10))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioFinal").value(7500.0));

        Reserva reservaOriginal = reservaRepository.findById(primeraReservaId).orElseThrow();
        assertThat(reservaOriginal.getPrecioFinal()).isEqualByComparingTo("5000.00");
    }

    @Test
    @DisplayName("R1: dos reservas simultáneas para el mismo turno dejan una sola reserva (201 y 409)")
    void debeGarantizarUnaSolaReservaAntePeticionesConcurrentes() throws Exception {
        Cancha cancha = canchaFutbol5();
        Usuario primerCliente = clienteDePrueba();
        Usuario segundoCliente = usuarioRepository.save(
                new Usuario("cliente-concurrente@test.com", "Cliente Concurrente", RolUsuario.CLIENTE, "hash-test"));
        usuariosCreadosIds.add(segundoCliente.getId());

        OffsetDateTime inicio = enFechaFutura(9);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        // Ambos hilos avisan que están listos y esperan la "largada" del hilo principal.
        CountDownLatch listos = new CountDownLatch(2);
        CountDownLatch largada = new CountDownLatch(1);

        try {
            Future<MvcResult> primera = executor.submit(
                    peticionConcurrente(cancha, primerCliente, inicio, listos, largada));
            Future<MvcResult> segunda = executor.submit(
                    peticionConcurrente(cancha, segundoCliente, inicio, listos, largada));

            assertThat(listos.await(5, TimeUnit.SECONDS))
                    .as("ambos hilos deben estar listos antes de la largada")
                    .isTrue();
            largada.countDown();

            MvcResult resultado1 = primera.get(10, TimeUnit.SECONDS);
            MvcResult resultado2 = segunda.get(10, TimeUnit.SECONDS);

            List<Integer> estados = List.of(
                    resultado1.getResponse().getStatus(),
                    resultado2.getResponse().getStatus());

            assertThat(estados).containsExactlyInAnyOrder(201, 409);

            MvcResult conflicto = resultado1.getResponse().getStatus() == 409 ? resultado1 : resultado2;
            assertThat(conflicto.getResponse().getContentAsString(StandardCharsets.UTF_8))
                    .contains("Reserva solapada");
        } finally {
            // Libera cualquier tarea que siga esperando y limpia los hilos.
            largada.countDown();
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        assertThat(reservaRepository.count()).isEqualTo(1);
    }

    // ── Helpers locales ─────────────────────────────────────────────────────

    private Callable<MvcResult> peticionConcurrente(
            Cancha cancha,
            Usuario usuario,
            OffsetDateTime inicio,
            CountDownLatch listos,
            CountDownLatch largada) {
        return () -> {
            listos.countDown();
            if (!largada.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("No se recibió la señal de largada");
            }
            return mockMvc.perform(post("/api/v1/reservas")
                            .header("Authorization", bearer(usuario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(jsonReserva(cancha.getId(), inicio)))
                    .andReturn();
        };
    }

    private Cancha canchaFutbol5() {
        return canchaRepository.findAll().stream()
                .filter(c -> "Cancha 1 - Fútbol 5".equals(c.getNombre()))
                .findFirst()
                .orElseThrow();
    }

    private Usuario clienteDePrueba() {
        return usuarioRepository.findByEmail("cliente@test.com").orElseThrow();
    }

    private OffsetDateTime enFechaFutura(int hora) {
        return LocalDate.now(ZoneOffset.UTC).plusDays(7).atTime(hora, 0).atOffset(ZoneOffset.UTC);
    }

    private String bearer(Usuario usuario) {
        return "Bearer " + jwtService.generarToken(usuario);
    }

    private String jsonReserva(Long canchaId, OffsetDateTime inicio) {
        return jsonReserva(canchaId, inicio, inicio.plusHours(1));
    }

    private String jsonReserva(Long canchaId, OffsetDateTime inicio, OffsetDateTime fin) {
        return """
                {
                    "canchaId": %d,
                    "fechaInicio": "%s",
                    "fechaFin": "%s"
                }
                """.formatted(canchaId, inicio, fin);
    }
}
