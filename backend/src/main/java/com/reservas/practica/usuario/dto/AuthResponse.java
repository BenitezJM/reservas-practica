package com.reservas.practica.usuario.dto;

public record AuthResponse(
    String token,
    UsuarioResponse usuario
) {}
