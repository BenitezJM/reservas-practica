package com.reservas.practica.common.exception;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.security.access.AccessDeniedException;

/**
 * Manejo centralizado de excepciones para toda la API.
 * Devuelve respuestas en formato Problem Details (RFC 7807).
 *
 * <p>Extiende {@link ResponseEntityExceptionHandler} para reusar el manejo
 * estándar de Spring (ej: errores de validación Bean Validation) y agrega
 * handlers para las excepciones de dominio del proyecto.</p>
 */

//Interceptor global para todos los @RestController
// Si un controller (o un service al que llamó ese controller) lanza una excepción y nadie la atrapó con try/catch, 
// Spring busca si existe un método en @RestControllerAdvice que sepa manejarla 
// y devuelve su resultado directamente como JSON al cliente.
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ── Excepciones de dominio ──────────────────────────────────────────────

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail handleRecursoNoEncontrado(RecursoNoEncontradoException ex, WebRequest request) {
        return buildProblemDetail(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(), request);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ProblemDetail handleReglaNegocio(ReglaNegocioException ex, WebRequest request) {
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "Regla de negocio violada", ex.getMessage(), request);
    }

    @ExceptionHandler(EmailDuplicadoException.class)
    public ProblemDetail handleEmailDuplicado(EmailDuplicadoException ex, WebRequest request) {
        return buildProblemDetail(HttpStatus.CONFLICT, "Email duplicado", ex.getMessage(), request);
    }

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ProblemDetail handleCredencialesInvalidas(CredencialesInvalidasException ex, WebRequest request) {
        return buildProblemDetail(HttpStatus.UNAUTHORIZED, "Credenciales inválidas", ex.getMessage(), request);
    }

    @ExceptionHandler(ReservaSolapadaException.class)
    public ProblemDetail handleReservaSolapada(ReservaSolapadaException ex, WebRequest request) {
        return buildProblemDetail(HttpStatus.CONFLICT, "Reserva solapada", ex.getMessage(), request);
    }

    // ── Violación de constraint de BD (incluye exclusion constraint R1) ─────

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex, WebRequest request) {
        String rootMessage = extractRootCauseMessage(ex);

        if (rootMessage.contains("no_solapar_reservas_activas")) {
            return buildProblemDetail(
                    HttpStatus.CONFLICT,
                    "Reserva solapada",
                    "El turno solicitado ya se encuentra reservado por otra reserva activa",
                    request
            );
        }

        log.error("Violación de integridad de datos no esperada", ex);
        return buildProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno",
                "Error de integridad de datos",
                request
        );
    }

    // ── Validación Bean Validation (sobrescribe el handler de Spring) ───────

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        String detalle = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .sorted()
                .reduce((a, b) -> a + "; " + b)
                .orElse("Error de validación");

        ProblemDetail problem = buildProblemDetail(HttpStatus.BAD_REQUEST, "Error de validación", detalle, request);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    // ── Fallback para excepciones no controladas ────────────────────────────

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGenericException(Exception ex, WebRequest request) {
        log.error("Error inesperado", ex);
        return buildProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno",
                "Ha ocurrido un error inesperado",
                request
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        log.error("Acceso denegado", ex);        
        return buildProblemDetail(
            HttpStatus.FORBIDDEN,
            "Acceso denegado",
            "No tiene permisos para acceder a este recurso",
            request
        );
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private ProblemDetail buildProblemDetail(HttpStatus status, String title, String detail, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("about:blank"));
        problem.setInstance(URI.create(extractPath(request)));
        return problem;
    }

    private String extractPath(WebRequest request) {
        String description = request.getDescription(false);
        // WebRequest.getDescription(false) devuelve "uri=/path/resource"
        return description.startsWith("uri=") ? description.substring(4) : description;
    }

    private String extractRootCauseMessage(Throwable ex) {
        Throwable cause = ex;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() != null ? cause.getMessage().toLowerCase() : "";
    }
}

