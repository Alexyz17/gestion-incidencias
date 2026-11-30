package com.alexvillar.incidencias.exception;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Todos los errores de la API salen como ProblemDetail (RFC 9457).
 * Heredar de ResponseEntityExceptionHandler cubre también los errores propios de Spring MVC
 * (ruta inexistente, método no permitido, JSON mal formado...) con el mismo formato.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(IncidenciaNoEncontradaException.class)
    ProblemDetail noEncontrada(IncidenciaNoEncontradaException ex) {
        return problema(HttpStatus.NOT_FOUND, "Incidencia no encontrada", ex.getMessage());
    }

    @ExceptionHandler(IncidenciaCerradaException.class)
    ProblemDetail cerrada(IncidenciaCerradaException ex) {
        return problema(HttpStatus.CONFLICT, "Incidencia cerrada", ex.getMessage());
    }

    // Es un dato del cuerpo de la petición, no el recurso de la URL: 400, no 404
    @ExceptionHandler(UsuarioNoEncontradoException.class)
    ProblemDetail usuarioNoEncontrado(UsuarioNoEncontradoException ex) {
        return problema(HttpStatus.BAD_REQUEST, "Datos no válidos", ex.getMessage());
    }

    // @Version: otra petición la modificó entre la lectura y el UPDATE
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail cambioConcurrente(OptimisticLockingFailureException ex) {
        return problema(HttpStatus.CONFLICT, "Cambio concurrente",
                "Otra petición ha modificado la incidencia. Vuelve a cargarla e inténtalo de nuevo");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception ex) {
        log.error("Error no controlado", ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", "Se ha producido un error inesperado");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errores.putIfAbsent(e.getField(), e.getDefaultMessage()));

        ProblemDetail body = problema(HttpStatus.BAD_REQUEST, "Datos no válidos", "Revisa los campos indicados");
        body.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(body);
    }

    // Por ejemplo ?estado=FOO
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalle = "Valor no válido para '" + ex.getPropertyName() + "'";
        Class<?> tipo = ex.getRequiredType();
        if (tipo != null && tipo.isEnum()) {
            detalle += ". Valores permitidos: " + Arrays.toString(tipo.getEnumConstants());
        }
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Parámetro no válido", detalle));
    }

    // JSON mal formado o enum desconocido en el cuerpo (p. ej. "estado": "REABIERTA")
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Cuerpo no válido",
                "El JSON está mal formado o contiene valores no permitidos"));
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalle);
        problema.setTitle(titulo);
        return problema;
    }
}
