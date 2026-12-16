package com.reservas.practica.usuario.dto;

import com.reservas.practica.usuario.RolUsuario;
import com.reservas.practica.usuario.Usuario;

public record UsuarioResponse(
    Long id,
    String nombre,
    String email,
    RolUsuario rol
) {
    public static UsuarioResponse fromEntity(Usuario usuario) {
        return new UsuarioResponse(
            usuario.getId(),
            usuario.getNombre(),
            usuario.getEmail(),
            usuario.getRol()
        );
    }
}
