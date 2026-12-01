package com.reservas.practica.common.exception;

/**
 * Se lanza cuando se viola una regla de negocio (horario fuera de apertura, fecha en el pasado, etc.).
 * Resulta en HTTP 400 Bad Request.
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
