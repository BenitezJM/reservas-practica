package com.reservas.practica.usuario;

import com.reservas.practica.common.exception.CredencialesInvalidasException;
import com.reservas.practica.common.exception.EmailDuplicadoException;
import com.reservas.practica.security.JwtService;
import com.reservas.practica.usuario.dto.AuthResponse;
import com.reservas.practica.usuario.dto.LoginRequest;
import com.reservas.practica.usuario.dto.RegistroRequest;
import com.reservas.practica.usuario.dto.UsuarioResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse registrar(RegistroRequest request) {
        String email = normalizarEmail(request.email());

        if (usuarioRepository.findByEmail(email).isPresent()) {
            throw new EmailDuplicadoException("Ya existe un usuario con el email " + email);
        }

        Usuario usuario = new Usuario(
                email,
                request.nombre(),
                RolUsuario.CLIENTE,
                passwordEncoder.encode(request.password())
        );
        Usuario guardado = usuarioRepository.save(usuario);

        return new AuthResponse(jwtService.generarToken(guardado), UsuarioResponse.fromEntity(guardado));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizarEmail(request.email());

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new CredencialesInvalidasException("Credenciales inválidas"));

        if (!passwordEncoder.matches(request.password(), usuario.getPasswordHash())) {
            throw new CredencialesInvalidasException("Credenciales inválidas");
        }

        return new AuthResponse(jwtService.generarToken(usuario), UsuarioResponse.fromEntity(usuario));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
