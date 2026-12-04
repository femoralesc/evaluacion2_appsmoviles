package com.example.juntavecinal.finanzas.controlador;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.servicio.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.UUID;
@RestController
public class ControladorFinanzas {
    private final ServicioFinanzas finanzas;
    public ControladorFinanzas(ServicioFinanzas finanzas) { this.finanzas=finanzas; }
    @PostMapping("/api/v1/movimientos")
    public ResponseEntity<MovimientoVista> registrarMovimiento(@AuthenticationPrincipal Jwt identidad,
        @RequestHeader("Idempotency-Key") UUID clave,@Valid @RequestBody SolicitudMovimiento solicitud) {
        return responderRegistro(finanzas.registrarMovimiento(UUID.fromString(identidad.getSubject()),clave,solicitud));
    }
    @PostMapping("/api/v1/reservas/{id}/pago")
    public ResponseEntity<MovimientoVista> registrarPago(@AuthenticationPrincipal Jwt identidad,@PathVariable UUID id,
        @RequestHeader("Idempotency-Key") UUID clave,@Valid @RequestBody SolicitudPago solicitud) {
        return responderRegistro(finanzas.registrarPago(UUID.fromString(identidad.getSubject()),id,clave,solicitud));
    }
    @GetMapping("/api/v1/reservas/{id}/pago")
    public ResponseEntity<EstadoPagoReserva> obtenerEstadoPago(@AuthenticationPrincipal Jwt identidad,@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(finanzas.obtenerEstadoPago(UUID.fromString(identidad.getSubject()),id));
    }
    @GetMapping("/api/v1/finanzas/resumen")
    public ResponseEntity<ResumenFinanciero> obtenerResumen(@AuthenticationPrincipal Jwt identidad,@RequestParam String mes) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(finanzas.obtenerResumen(UUID.fromString(identidad.getSubject()),convertirMes(mes)));
    }
    @GetMapping("/api/v1/movimientos")
    public ResponseEntity<PaginaResultados<MovimientoVista>> listar(@AuthenticationPrincipal Jwt identidad,@RequestParam String mes,
        @RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="20") int tamano) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(finanzas.listarMovimientos(UUID.fromString(identidad.getSubject()),convertirMes(mes),pagina,tamano));
    }
    private ResponseEntity<MovimientoVista> responderRegistro(ResultadoRegistro resultado) {
        return ResponseEntity.status(resultado.creado()?HttpStatus.CREATED:HttpStatus.OK).cacheControl(CacheControl.noStore()).body(resultado.movimiento());
    }
    private YearMonth convertirMes(String mes) {
        try {
            if(!mes.matches("[0-9]{4}-(0[1-9]|1[0-2])")) throw new DateTimeException("Formato");
            return YearMonth.parse(mes);
        } catch(DateTimeException error) { throw new FalloServicio(HttpStatus.BAD_REQUEST,"MES_INVALIDO","El mes debe tener formato yyyy-MM."); }
    }
}
