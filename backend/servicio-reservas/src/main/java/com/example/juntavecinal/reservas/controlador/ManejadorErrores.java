package com.example.juntavecinal.reservas.controlador;

import com.example.juntavecinal.reservas.model.ErrorApi;
import com.example.juntavecinal.reservas.servicio.FalloServicio;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import java.sql.SQLException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class ManejadorErrores {
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorApi> manejarConcurrencia(OptimisticLockingFailureException error) {
        return responder(HttpStatus.CONFLICT, "RESERVA_EN_CONFLICTO", "La solicitud cambió. Actualiza los datos antes de continuar.", Map.of());
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorApi> manejarRestriccion(DataIntegrityViolationException error) {
        if (error.getMostSpecificCause() instanceof SQLException causa && "23514".equals(causa.getSQLState())) {
            return responder(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", "Los datos no cumplen las reglas de la reserva.", Map.of());
        }
        return responder(HttpStatus.CONFLICT, "RESERVA_EN_CONFLICTO", "La solicitud o el bloque cambió. Actualiza los datos antes de continuar.", Map.of());
    }
    @ExceptionHandler(FalloServicio.class)
    public ResponseEntity<ErrorApi> manejarFallo(FalloServicio error) {
        return responder(error.obtenerEstado(), error.obtenerCodigo(), error.getMessage(), Map.of());
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorApi> manejarValidacion(MethodArgumentNotValidException error) {
        Map<String, String> campos = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(campo ->
            campos.putIfAbsent(campo.getField(), campo.getDefaultMessage()));
        return responder(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", "Revisa los campos del formulario.", campos);
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        org.springframework.web.bind.MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorApi> manejarFormato(Exception error) {
        return responder(HttpStatus.BAD_REQUEST, "FORMATO_INVALIDO", "El formato de la solicitud no es válido.", Map.of());
    }
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorApi> manejarBaseDatos(DataAccessException error) {
        return responder(HttpStatus.SERVICE_UNAVAILABLE, "DATOS_NO_DISPONIBLES", "Los datos no están disponibles. Inténtalo nuevamente.", Map.of());
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorApi> manejarInesperado(Exception error) {
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "No se pudo completar la operación.", Map.of());
    }
    private ResponseEntity<ErrorApi> responder(HttpStatus estado, String codigo, String mensaje, Map<String, String> campos) {
        return ResponseEntity.status(estado).cacheControl(CacheControl.noStore())
            .body(new ErrorApi(codigo, mensaje, campos, UUID.randomUUID().toString()));
    }
}

