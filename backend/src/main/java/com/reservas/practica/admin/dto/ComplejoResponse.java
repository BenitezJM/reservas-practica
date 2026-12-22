package com.reservas.practica.admin.dto;

import com.reservas.practica.complejo.Complejo;

import java.time.LocalTime;

public record ComplejoResponse(
        Long id,
        String nombre,
        String direccion,
        LocalTime horarioApertura,
        LocalTime horarioCierre,
        boolean activo
) {
    public static ComplejoResponse from(Complejo complejo) {
        return new ComplejoResponse(
                complejo.getId(),
                complejo.getNombre(),
                complejo.getDireccion(),
                complejo.getHoraApertura(),
                complejo.getHoraCierre(),
                complejo.isActivo()
        );
    }
}
