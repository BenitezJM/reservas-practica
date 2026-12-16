package com.reservas.practica.usuario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reservas.practica.TestcontainersConfiguration;
import com.reservas.practica.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class AuthControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final List<Long> usuariosCreadosIds = new ArrayList<>();

    @AfterEach
    void limpiarDatosPrueba() {
        if (!usuariosCreadosIds.isEmpty()) {
            usuarioRepository.deleteAllById(usuariosCreadosIds);
            usuariosCreadosIds.clear();
        }
    }

    @Test
    @DisplayName("POST /auth/registro crea un CLIENTE con contraseña hasheada y devuelve JWT (201)")
    void debeRegistrarUsuario() throws Exception {
        String email = emailUnico("registro");

        MvcResult result = mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro("Cliente Nuevo", email.toUpperCase(), "prueba123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = response.get("token").asText();
        Long usuarioId = response.get("usuario").get("id").asLong();
        usuariosCreadosIds.add(usuarioId);

        Usuario guardado = usuarioRepository.findById(usuarioId).orElseThrow();
        assertThat(guardado.getPasswordHash()).isNotEqualTo("prueba123");
        assertThat(passwordEncoder.matches("prueba123", guardado.getPasswordHash())).isTrue();
        assertThat(jwtService.esTokenValido(token)).isTrue();
        assertThat(jwtService.extraerEmail(token)).isEqualTo(email);
    }

    @Test
    @DisplayName("POST /auth/registro con email duplicado en distinto case devuelve 409")
    void debeRechazarEmailDuplicadoCaseInsensitive() throws Exception {
        String email = emailUnico("duplicado");

        MvcResult primero = mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro("Cliente Uno", email, "prueba123")))
                .andExpect(status().isCreated())
                .andReturn();
        usuariosCreadosIds.add(objectMapper.readTree(primero.getResponse().getContentAsString())
                .get("usuario").get("id").asLong());

        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro("Cliente Dos", email.toUpperCase(), "prueba456")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Email duplicado"))
                .andExpect(jsonPath("$.instance").value("/api/v1/auth/registro"));
    }

    @Test
    @DisplayName("POST /auth/registro con datos inválidos devuelve 400")
    void debeRechazarRegistroInvalido() throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro("", "email-invalido", "corto")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    @DisplayName("POST /auth/login con credenciales válidas devuelve 200 y JWT")
    void debePermitirLogin() throws Exception {
        String email = emailUnico("login");

        MvcResult registro = mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro("Cliente Login", email, "prueba123")))
                .andExpect(status().isCreated())
                .andReturn();
        usuariosCreadosIds.add(objectMapper.readTree(registro.getResponse().getContentAsString())
                .get("usuario").get("id").asLong());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(email.toUpperCase(), "prueba123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andReturn();

        String token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
        assertThat(jwtService.esTokenValido(token)).isTrue();
        assertThat(jwtService.extraerEmail(token)).isEqualTo(email);
    }

    @Test
    @DisplayName("POST /auth/login con contraseña inválida devuelve 401")
    void debeRechazarLoginConPasswordInvalida() throws Exception {
        String email = emailUnico("login-invalido");

        MvcResult registro = mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro("Cliente Login", email, "prueba123")))
                .andExpect(status().isCreated())
                .andReturn();
        usuariosCreadosIds.add(objectMapper.readTree(registro.getResponse().getContentAsString())
                .get("usuario").get("id").asLong());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(email, "password-incorrecta")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Credenciales inválidas"))
                .andExpect(jsonPath("$.instance").value("/api/v1/auth/login"));
    }

    @Test
    @DisplayName("POST /auth/login con email inexistente devuelve 401")
    void debeRechazarLoginConEmailInexistente() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(emailUnico("inexistente"), "prueba123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Credenciales inválidas"));
    }

    @Test
    @DisplayName("POST /auth/registro con body null devuelve 400")
    void debeRechazarRegistroConBodyNull() throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.instance").value("/api/v1/auth/registro"));
    }

    @Test
    @DisplayName("POST /auth/login con body null devuelve 400")
    void debeRechazarLoginConBodyNull() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.instance").value("/api/v1/auth/login"));
    }

    private String emailUnico(String prefijo) {
        return prefijo + "-" + UUID.randomUUID() + "@test.com";
    }

    private String jsonRegistro(String nombre, String email, String password) {
        return """
                {
                    "nombre": "%s",
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(nombre, email, password);
    }

    private String jsonLogin(String email, String password) {
        return """
                {
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);
    }
}
