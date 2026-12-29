package com.reservas.practica.admin;

import com.jayway.jsonpath.JsonPath;
import com.reservas.practica.complejo.Complejo;
import com.reservas.practica.complejo.ComplejoRepository;
import com.reservas.practica.security.JwtService;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;
import com.reservas.practica.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminCanchaControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ComplejoRepository complejoRepository;

    @Autowired
    private TarifaHorariaRepository tarifaHorariaRepository;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String clienteToken;
    private Complejo complejoActivo;

    @BeforeEach
    void setUp() {
        Usuario admin = usuarioRepository.findByEmail("admin@reservas.local")
                .orElseGet(() -> usuarioRepository.save(new Usuario("admin@reservas.local", "Admin", RolUsuario.ADMIN, "hash")));
        adminToken = jwtService.generarToken(admin);

        Usuario cliente = usuarioRepository.findByEmail("cliente-it@test.com")
                .orElseGet(() -> usuarioRepository.save(new Usuario("cliente-it@test.com", "Cliente", RolUsuario.CLIENTE, "hash")));
        clienteToken = jwtService.generarToken(cliente);

        complejoActivo = new Complejo("Complejo Canchas IT", LocalTime.of(8, 0), LocalTime.of(23, 0));
        complejoActivo.setDireccion("Av. Siempre Viva 742");
        complejoActivo.setActivo(true);
        complejoActivo = complejoRepository.save(complejoActivo);
    }

    @Test
    void listarComoClienteDevuelve403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/canchas")
                        .header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearYListarCanchasConFiltroPorComplejoDevuelve201Y200() throws Exception {
        String body = """
                {
                  "complejoId": %d,
                  "nombre": "Cancha Pádel 1",
                  "deporte": "PADEL",
                  "precioHora": 12000.00,
                  "activo": true
                }
                """.formatted(complejoActivo.getId());

        mockMvc.perform(post("/api/v1/admin/canchas")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.complejoId").value(complejoActivo.getId()))
                .andExpect(jsonPath("$.complejoNombre").value("Complejo Canchas IT"))
                .andExpect(jsonPath("$.nombre").value("Cancha Pádel 1"))
                .andExpect(jsonPath("$.deporte").value("PADEL"))
                .andExpect(jsonPath("$.precioHora").value(12000.00))
                .andExpect(jsonPath("$.activo").value(true));

        mockMvc.perform(get("/api/v1/admin/canchas")
                        .param("complejoId", complejoActivo.getId().toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Cancha Pádel 1"));
    }

    @Test
    void crearConPrecioNoPositivoDevuelve400() throws Exception {
        String body = """
                {
                  "complejoId": %d,
                  "nombre": "Cancha Gratis",
                  "deporte": "FUTBOL",
                  "precioHora": 0,
                  "activo": true
                }
                """.formatted(complejoActivo.getId());

        mockMvc.perform(post("/api/v1/admin/canchas")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void crearConDeporteInvalidoDevuelve400() throws Exception {
        String body = """
                {
                  "complejoId": %d,
                  "nombre": "Cancha Polo",
                  "deporte": "POLO",
                  "precioHora": 10000,
                  "activo": true
                }
                """.formatted(complejoActivo.getId());

        mockMvc.perform(post("/api/v1/admin/canchas")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void crearConComplejoInexistenteDevuelve404() throws Exception {
        String body = """
                {
                  "complejoId": 999999,
                  "nombre": "Cancha Fantasma",
                  "deporte": "TENIS",
                  "precioHora": 8000,
                  "activo": true
                }
                """;

        mockMvc.perform(post("/api/v1/admin/canchas")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void actualizarYCambiarEstadoCanchaActualizaPrecioYOcultaEnFlujoPublico() throws Exception {
        String crearBody = """
                {
                  "complejoId": %d,
                  "nombre": "Cancha Tenis 1",
                  "deporte": "TENIS",
                  "precioHora": 9000.00,
                  "activo": true
                }
                """.formatted(complejoActivo.getId());

        String response = mockMvc.perform(post("/api/v1/admin/canchas")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long canchaId = ((Number) JsonPath.read(response, "$.id")).longValue();

        String editarBody = """
                {
                  "complejoId": %d,
                  "nombre": "Cancha Tenis Techada",
                  "deporte": "TENIS",
                  "precioHora": 11500.00,
                  "activo": true
                }
                """.formatted(complejoActivo.getId());

        mockMvc.perform(put("/api/v1/admin/canchas/" + canchaId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editarBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Cancha Tenis Techada"))
                .andExpect(jsonPath("$.precioHora").value(11500.00));

        var tarifa = tarifaHorariaRepository.findFirstByCanchaIdOrderByCreadaEnDescIdDesc(canchaId)
                .orElseThrow();
        assertThat(tarifa.getPrecio()).isEqualByComparingTo(new BigDecimal("11500.00"));

        LocalDate manana = LocalDate.now().plusDays(1);
        mockMvc.perform(get("/api/v1/canchas/" + canchaId + "/disponibilidad")
                        .param("fecha", manana.toString()))
                .andExpect(status().isOk());

        // Desactivar la cancha debe ocultarla del flujo público (404)
        mockMvc.perform(patch("/api/v1/admin/canchas/" + canchaId + "/estado")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(get("/api/v1/canchas/" + canchaId + "/disponibilidad")
                        .param("fecha", manana.toString()))
                .andExpect(status().isNotFound());

        // Reactivar cancha pero desactivar complejo también debe ocultarla del flujo público (404)
        mockMvc.perform(patch("/api/v1/admin/canchas/" + canchaId + "/estado")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": true}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/admin/complejos/" + complejoActivo.getId() + "/estado")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/canchas/" + canchaId + "/disponibilidad")
                        .param("fecha", manana.toString()))
                .andExpect(status().isNotFound());
    }
}
