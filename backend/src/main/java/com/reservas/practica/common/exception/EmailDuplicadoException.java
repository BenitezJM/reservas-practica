package com.reservas.practica.common.exception;

/**
 * Se lanza cuando se intenta registrar un email ya existente (R7).
 * Resulta en HTTP 409 Conflict.
 */
public class EmailDuplicadoException extends RuntimeException {

    public EmailDuplicadoException(String mensaje) {
        super(mensaje);
    }
}
