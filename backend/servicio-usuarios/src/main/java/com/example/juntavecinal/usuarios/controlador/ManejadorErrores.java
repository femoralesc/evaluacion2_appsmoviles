package com.example.juntavecinal.usuarios.controlador;

import com.example.juntavecinal.usuarios.model.ErrorApi;
import com.example.juntavecinal.usuarios.servicio.FalloServicio;
import org.springframework.dao.DataAccessException;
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
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class, org.springframework.web.bind.ServletRequestBindingException.class})
    public ResponseEntity<ErrorApi> manejarFormato(Exception error) {
        return responder(HttpStatus.BAD_REQUEST, "FORMATO_INVALIDO", "El formato de la solicitud no es válido.", Map.of());
    }
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorApi> manejarBaseDatos(DataAccessException error) {
        return responder(HttpStatus.SERVICE_UNAVAILABLE, "DATOS_NO_DISPONIBLES", "Los datos no están disponibles. Inténtalo nuevamente.", Map.of());
    }
    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorApi> manejarConcurrencia(Exception error) {
        return responder(HttpStatus.CONFLICT, "REGISTRO_MODIFICADO", "La solicitud cambió. Actualiza la lista antes de volver a decidir.", Map.of());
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
