package com.reservas.practica.common.exception;

/**
 * Se lanza cuando se intenta crear una reserva que se solapa con otra reserva activa (Regla R1).
 * Resulta en HTTP 409 Conflict.
 */
public class ReservaSolapadaException extends RuntimeException {

    public ReservaSolapadaException(String mensaje) {
        super(mensaje);
    }
}
