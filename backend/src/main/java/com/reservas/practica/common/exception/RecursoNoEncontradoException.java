package com.reservas.practica.common.exception;

/**
 * Se lanza cuando un recurso solicitado (cancha, usuario, etc.) no existe en el sistema.
 * Resulta en HTTP 404 Not Found.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
