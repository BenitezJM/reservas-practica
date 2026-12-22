package com.reservas.practica.config;

import com.reservas.practica.security.JwtAuthenticationFilter;
import com.reservas.practica.security.JwtService;
import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;
import com.reservas.practica.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityConfigTest.DummyController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, SecurityConfigTest.DummyController.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @RestController
    static class DummyController {

        @GetMapping("/api/v1/canchas/{id}/disponibilidad")
        String disponibilidad(@PathVariable Long id) {
            return "ok";
        }

        @PostMapping("/api/v1/reservas")
        String crearReserva() {
            return "creada";
        }

        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/api/v1/admin/ping")
        String adminPing() {
            return "pong";
        }

        @GetMapping("/api/v1/admin/directo")
        String adminDirecto() {
            return "ok";
        }
    }

    @Test
    void endpointPublicoDisponibilidadEsAccesibleSinToken() throws Exception {
        mockMvc.perform(get("/api/v1/canchas/1/disponibilidad"))
                .andExpect(status().isOk());
    }

    @Test
    void endpointProtegidoSinTokenDevuelve401ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/reservas"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    @Test
    void endpointProtegidoConTokenInvalidoDevuelve401() throws Exception {
        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", "Bearer token.invalido.firma"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void endpointProtegidoConTokenValidoPermiteAcceso() throws Exception {
        Usuario cliente = new Usuario("cliente@test.com", "Cliente", RolUsuario.CLIENTE, "hash");
        cliente.setId(1L);
        String token = jwtService.generarToken(cliente);
        when(usuarioRepository.findByEmail("cliente@test.com")).thenReturn(Optional.of(cliente));

        mockMvc.perform(post("/api/v1/reservas")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void endpointAdminConRolClienteDevuelve403ProblemDetail() throws Exception {
        Usuario cliente = new Usuario("cliente@test.com", "Cliente", RolUsuario.CLIENTE, "hash");
        cliente.setId(1L);
        String token = jwtService.generarToken(cliente);
        when(usuarioRepository.findByEmail("cliente@test.com")).thenReturn(Optional.of(cliente));

        mockMvc.perform(get("/api/v1/admin/ping")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Acceso denegado"));
    }

    @Test
    void endpointAdminSinPreAuthorizeConRolClienteDevuelve403() throws Exception {
        Usuario cliente = new Usuario("cliente@test.com", "Cliente", RolUsuario.CLIENTE, "hash");
        cliente.setId(1L);
        String token = jwtService.generarToken(cliente);
        when(usuarioRepository.findByEmail("cliente@test.com")).thenReturn(Optional.of(cliente));

        mockMvc.perform(get("/api/v1/admin/directo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void endpointAdminConRolAdminDevuelve200() throws Exception {
        Usuario admin = new Usuario("admin@test.com", "Admin", RolUsuario.ADMIN, "hash");
        admin.setId(2L);
        String token = jwtService.generarToken(admin);
        when(usuarioRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));

        mockMvc.perform(get("/api/v1/admin/directo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}
