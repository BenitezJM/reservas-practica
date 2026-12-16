package com.reservas.practica.common.exception;

/**
 * Se lanza cuando el email o la contraseña no son válidos en el login.
 * Resulta en HTTP 401 Unauthorized.
 */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
