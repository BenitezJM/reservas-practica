package com.reservas.practica.common.exception;

import com.reservas.practica.reserva.dto.CrearReservaRequest;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests unitarios del {@link GlobalExceptionHandler} usando {@link MockMvcBuilders#standaloneSetup}.
 *
 * <p>Se usa un controlador auxiliar ({@link TestController}) sin levantar el contexto completo
 * de Spring Boot para verificar que el handler produce la estructura Problem Details (RFC 7807)
 * esperada ante cada tipo de excepción.</p>
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ── Controlador auxiliar para provocar las excepciones ──────────────────

    @RestController
    static class TestController {

        @GetMapping("/test/recurso-no-encontrado")
        public void recursoNoEncontrado() {
            throw new RecursoNoEncontradoException("Cancha con id 99 no encontrada");
        }

        @GetMapping("/test/regla-negocio")
        public void reglaNegocio() {
            throw new ReglaNegocioException("El turno solicitado está fuera del horario de apertura");
        }

        @GetMapping("/test/reserva-solapada")
        public void reservaSolapada() {
            throw new ReservaSolapadaException("El turno 08:00-09:00 ya está reservado");
        }

        @GetMapping("/test/data-integrity-solapamiento")
        public void dataIntegritySolapamiento() {
            // Simula la excepción que PostgreSQL lanza al violar la exclusion constraint
            var cause = new RuntimeException(
                    "ERROR: conflicting key value violates exclusion constraint \"no_solapar_reservas_activas\""
            );
            throw new DataIntegrityViolationException("could not execute statement", cause);
        }

        @GetMapping("/test/data-integrity-otra")
        public void dataIntegrityOtra() {
            var cause = new RuntimeException("ERROR: duplicate key value violates unique constraint \"usuario_email_key\"");
            throw new DataIntegrityViolationException("could not execute statement", cause);
        }

        @GetMapping("/test/error-inesperado")
        public void errorInesperado() {
            throw new RuntimeException("NullPointerException inesperada");
        }

        @PostMapping("/test/validacion")
        public void validacion(@Valid @RequestBody CrearReservaRequest request) {
            // La validación Bean Validation falla antes de ejecutar este método
        }
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("RecursoNoEncontradoException → 404 con Problem Details")
    void debeDevolver404CuandoRecursoNoExiste() throws Exception {
        mockMvc.perform(get("/test/recurso-no-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cancha con id 99 no encontrada"))
                .andExpect(jsonPath("$.instance").value("/test/recurso-no-encontrado"));
    }

    @Test
    @DisplayName("ReglaNegocioException → 400 con Problem Details")
    void debeDevolver400CuandoReglaNegocioViolada() throws Exception {
        mockMvc.perform(get("/test/regla-negocio"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Regla de negocio violada"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("El turno solicitado está fuera del horario de apertura"))
                .andExpect(jsonPath("$.instance").value("/test/regla-negocio"));
    }

    @Test
    @DisplayName("ReservaSolapadaException → 409 con Problem Details")
    void debeDevolver409CuandoReservaSolapada() throws Exception {
        mockMvc.perform(get("/test/reserva-solapada"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Reserva solapada"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("El turno 08:00-09:00 ya está reservado"))
                .andExpect(jsonPath("$.instance").value("/test/reserva-solapada"));
    }

    @Test
    @DisplayName("DataIntegrityViolation con exclusion constraint → 409 Conflict")
    void debeDevolver409CuandoExclusionConstraintViolada() throws Exception {
        mockMvc.perform(get("/test/data-integrity-solapamiento"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Reserva solapada"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("El turno solicitado ya se encuentra reservado por otra reserva activa"))
                .andExpect(jsonPath("$.instance").value("/test/data-integrity-solapamiento"));
    }

    @Test
    @DisplayName("DataIntegrityViolation sin exclusion constraint → 500 Internal Server Error")
    void debeDevolver500CuandoDataIntegrityNoEsSolapamiento() throws Exception {
        mockMvc.perform(get("/test/data-integrity-otra"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Error interno"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("Error de integridad de datos"))
                .andExpect(jsonPath("$.instance").value("/test/data-integrity-otra"));
    }

    @Test
    @DisplayName("Exception genérica → 500 con Problem Details")
    void debeDevolver500CuandoErrorInesperado() throws Exception {
        mockMvc.perform(get("/test/error-inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Error interno"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("Ha ocurrido un error inesperado"))
                .andExpect(jsonPath("$.instance").value("/test/error-inesperado"));
    }

    @Test
    @DisplayName("Bean Validation falla → 400 con detalle de campos inválidos")
    void debeDevolver400CuandoValidacionFalla() throws Exception {
        String jsonInvalido = """
                {
                    "canchaId": null,
                    "usuarioId": null,
                    "fechaInicio": null,
                    "fechaFin": null
                }
                """;

        mockMvc.perform(post("/test/validacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value(containsString("canchaId: El id de la cancha es obligatorio")))
                .andExpect(jsonPath("$.instance").value("/test/validacion"));
    }
}
