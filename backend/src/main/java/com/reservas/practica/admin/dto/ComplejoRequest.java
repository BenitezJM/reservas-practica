package com.reservas.practica.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record ComplejoRequest(
        @NotBlank(message = "El nombre es obligatorio")
        String nombre,
        @NotBlank(message = "La dirección es obligatoria")
        String direccion,
        @NotNull(message = "El horario de apertura es obligatorio")
        LocalTime horarioApertura,
        @NotNull(message = "El horario de cierre es obligatorio")
        LocalTime horarioCierre,
        boolean activo
) {
}
