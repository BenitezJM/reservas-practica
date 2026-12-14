package com.reservas.practica.security;

import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "dev-only-secret-key-change-in-production-32bytes-min";

    @Test
    void generaYValidaTokenCorrectamente() {
        JwtService jwtService = new JwtService(SECRET, 60_000L);
        Usuario usuario = new Usuario("cliente@test.com", "Cliente Test", RolUsuario.CLIENTE, "hash");
        usuario.setId(1L);

        String token = jwtService.generarToken(usuario);

        assertThat(jwtService.esTokenValido(token)).isTrue();
        assertThat(jwtService.extraerEmail(token)).isEqualTo("cliente@test.com");
    }

    @Test
    void rechazaTokenExpirado() {
        JwtService jwtService = new JwtService(SECRET, -1_000L);
        Usuario usuario = new Usuario("cliente@test.com", "Cliente Test", RolUsuario.CLIENTE, "hash");
        usuario.setId(1L);

        String token = jwtService.generarToken(usuario);

        assertThat(jwtService.esTokenValido(token)).isFalse();
    }

    @Test
    void rechazaTokenManipulado() {
        JwtService jwtService = new JwtService(SECRET, 60_000L);

        assertThat(jwtService.esTokenValido("token.invalido.firma")).isFalse();
    }
}
