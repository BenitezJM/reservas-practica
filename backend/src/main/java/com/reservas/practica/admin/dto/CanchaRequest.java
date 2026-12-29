package com.reservas.practica.admin.dto;

import com.reservas.practica.complejo.Deporte;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CanchaRequest(
        @NotNull(message = "El complejo es obligatorio")
        Long complejoId,
        @NotBlank(message = "El nombre es obligatorio")
        String nombre,
        @NotNull(message = "El deporte es obligatorio")
        Deporte deporte,
        @NotNull(message = "El precio por hora es obligatorio")
        @Positive(message = "El precio por hora debe ser mayor a 0")
        BigDecimal precioHora,
        boolean activo
) {
}
