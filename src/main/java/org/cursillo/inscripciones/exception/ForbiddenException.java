package org.cursillo.inscripciones.exception;

/**
 * El usuario está autenticado pero no puede operar sobre este recurso (403).
 * Ej.: un alumno que intenta crear una inscripción a nombre de otro alumno.
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
