package com.reservas.practica.usuario;

import com.reservas.practica.common.exception.ReglaNegocioException;
import com.reservas.practica.usuario.dto.AuthResponse;
import com.reservas.practica.usuario.dto.LoginRequest;
import com.reservas.practica.usuario.dto.RegistroRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registrar(@Valid @RequestBody RegistroRequest request) {
        if (request == null) {
            throw new ReglaNegocioException("El cuerpo de la solicitud es obligatorio");
        }
        return authService.registrar(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        if (request == null) {
            throw new ReglaNegocioException("El cuerpo de la solicitud es obligatorio");
        }
        return authService.login(request);
    }
}
