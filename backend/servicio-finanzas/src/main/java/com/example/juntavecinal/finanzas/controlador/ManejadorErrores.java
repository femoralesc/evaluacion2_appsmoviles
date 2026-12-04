package com.example.juntavecinal.finanzas.controlador;
import com.example.juntavecinal.finanzas.model.ErrorApi;
import com.example.juntavecinal.finanzas.servicio.FalloServicio;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.sql.SQLException;
import java.util.*;
@RestControllerAdvice
public class ManejadorErrores {
    @ExceptionHandler(FalloServicio.class)
    public ResponseEntity<ErrorApi> manejarFallo(FalloServicio error) {
        return responder(error.obtenerEstado(),error.obtenerCodigo(),error.getMessage(),Map.of());
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorApi> manejarValidacion(MethodArgumentNotValidException error) {
        Map<String,String> campos=new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(campo->campos.putIfAbsent(campo.getField(),campo.getDefaultMessage()));
        return responder(HttpStatus.BAD_REQUEST,"DATOS_INVALIDOS","Revisa los campos del formulario.",campos);
    }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class,ServletRequestBindingException.class})
    public ResponseEntity<ErrorApi> manejarFormato(Exception error) {
        return responder(HttpStatus.BAD_REQUEST,"FORMATO_INVALIDO","El formato de la solicitud no es válido.",Map.of());
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorApi> manejarRestriccion(DataIntegrityViolationException error) {
        if(error.getMostSpecificCause() instanceof SQLException causa && "23514".equals(causa.getSQLState())) {
            return responder(HttpStatus.BAD_REQUEST,"DATOS_INVALIDOS","Los datos no cumplen las reglas financieras.",Map.of());
        }
        return responder(HttpStatus.CONFLICT,"REGISTRO_EN_CONFLICTO","La reserva ya tiene un pago o la clave de reintento está en uso.",Map.of());
    }
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorApi> manejarDatos(DataAccessException error) {
        return responder(HttpStatus.SERVICE_UNAVAILABLE,"DATOS_NO_DISPONIBLES","Los datos no están disponibles. Inténtalo nuevamente.",Map.of());
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorApi> manejarInesperado(Exception error) {
        return responder(HttpStatus.INTERNAL_SERVER_ERROR,"ERROR_INTERNO","No se pudo completar la operación.",Map.of());
    }
    private ResponseEntity<ErrorApi> responder(HttpStatus estado,String codigo,String mensaje,Map<String,String> campos) {
        return ResponseEntity.status(estado).cacheControl(CacheControl.noStore())
            .body(new ErrorApi(codigo,mensaje,campos,UUID.randomUUID().toString()));
    }
}
