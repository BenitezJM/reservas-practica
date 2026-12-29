package com.reservas.practica.admin.dto;

import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.Deporte;

import java.math.BigDecimal;

public record CanchaResponse(
        Long id,
        Long complejoId,
        String complejoNombre,
        String nombre,
        Deporte deporte,
        BigDecimal precioHora,
        boolean activo
) {
    public static CanchaResponse from(Cancha cancha, BigDecimal precioHora) {
        return new CanchaResponse(
                cancha.getId(),
                cancha.getComplejo().getId(),
                cancha.getComplejo().getNombre(),
                cancha.getNombre(),
                cancha.getDeporte(),
                precioHora,
                cancha.isActiva()
        );
    }
}
