package com.reservas.practica.admin;

import com.reservas.practica.security.JwtService;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminComplejoControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String clienteToken;

    @BeforeEach
    void setUp() {
        Usuario admin = usuarioRepository.findByEmail("admin@reservas.local")
                .orElseGet(() -> usuarioRepository.save(new Usuario("admin@reservas.local", "Admin", RolUsuario.ADMIN, "hash")));
        adminToken = jwtService.generarToken(admin);

        Usuario cliente = usuarioRepository.findByEmail("cliente-it@test.com")
                .orElseGet(() -> usuarioRepository.save(new Usuario("cliente-it@test.com", "Cliente", RolUsuario.CLIENTE, "hash")));
        clienteToken = jwtService.generarToken(cliente);
    }

    @Test
    void listarComoClienteDevuelve403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/complejos")
                        .header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearYListarComplejoComoAdminDevuelve201Y200() throws Exception {
        String body = """
                {
                  "nombre": "Complejo Norte",
                  "direccion": "Av. Libertador 1234",
                  "horarioApertura": "08:00",
                  "horarioCierre": "23:00",
                  "activo": true
                }
                """;

        mockMvc.perform(post("/api/v1/admin/complejos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Complejo Norte"))
                .andExpect(jsonPath("$.direccion").value("Av. Libertador 1234"))
                .andExpect(jsonPath("$.activo").value(true));

        mockMvc.perform(get("/api/v1/admin/complejos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Complejo Norte')]").exists());
    }

    @Test
    void crearConHorarioAperturaIgualOMayorACierreDevuelve400() throws Exception {
        String body = """
                {
                  "nombre": "Complejo Inválido",
                  "direccion": "Calle Falsa 123",
                  "horarioApertura": "22:00",
                  "horarioCierre": "20:00",
                  "activo": true
                }
                """;

        mockMvc.perform(post("/api/v1/admin/complejos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void actualizarComplejoInexistenteDevuelve404() throws Exception {
        String body = """
                {
                  "nombre": "Complejo X",
                  "direccion": "Calle 1",
                  "horarioApertura": "08:00",
                  "horarioCierre": "22:00",
                  "activo": true
                }
                """;

        mockMvc.perform(put("/api/v1/admin/complejos/999999")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void actualizarYCambiarEstadoComplejoDevuelve200() throws Exception {
        String crearBody = """
                {
                  "nombre": "Complejo Sur",
                  "direccion": "Av. Mitre 500",
                  "horarioApertura": "09:00",
                  "horarioCierre": "22:00",
                  "activo": true
                }
                """;

        String response = mockMvc.perform(post("/api/v1/admin/complejos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long id = com.jayway.jsonpath.JsonPath.read(response, "$.id") instanceof Integer i
                ? i.longValue()
                : ((Number) com.jayway.jsonpath.JsonPath.read(response, "$.id")).longValue();

        String editarBody = """
                {
                  "nombre": "Complejo Sur Renovado",
                  "direccion": "Av. Mitre 550",
                  "horarioApertura": "08:00",
                  "horarioCierre": "23:30",
                  "activo": true
                }
                """;

        mockMvc.perform(put("/api/v1/admin/complejos/" + id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editarBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Complejo Sur Renovado"));

        mockMvc.perform(patch("/api/v1/admin/complejos/" + id + "/estado")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }
}
