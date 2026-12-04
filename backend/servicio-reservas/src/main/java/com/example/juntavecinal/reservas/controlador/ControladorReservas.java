package com.example.juntavecinal.reservas.controlador;
import com.example.juntavecinal.reservas.model.*;
import com.example.juntavecinal.reservas.servicio.ServicioReservas;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;
@RestController
public class ControladorReservas {
    private final ServicioReservas reservas;
    public ControladorReservas(ServicioReservas reservas) { this.reservas = reservas; }
    @GetMapping("/api/v1/reservas")
    public ResponseEntity<PaginaResultados<ReservaVista>> listar(@AuthenticationPrincipal Jwt identidad,
        @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) {
        return respuesta(reservas.listar(UUID.fromString(identidad.getSubject()), pagina, tamano));
    }
    @GetMapping("/api/v1/disponibilidad")
    public ResponseEntity<DisponibilidadReserva> disponibilidad(@AuthenticationPrincipal Jwt identidad,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return respuesta(reservas.obtenerDisponibilidad(UUID.fromString(identidad.getSubject()), fecha));
    }
    @PostMapping("/api/v1/reservas")
    public ResponseEntity<ReservaVista> solicitar(@AuthenticationPrincipal Jwt identidad, @Valid @RequestBody SolicitudReserva solicitud) {
        var reserva = reservas.solicitar(UUID.fromString(identidad.getSubject()), solicitud);
        return ResponseEntity.created(URI.create("/api/v1/reservas/" + reserva.id())).cacheControl(CacheControl.noStore()).body(reserva);
    }
    @PutMapping("/api/v1/reservas/{id}")
    public ResponseEntity<ReservaVista> editar(@AuthenticationPrincipal Jwt identidad, @PathVariable UUID id, @Valid @RequestBody EdicionReserva solicitud) {
        return respuesta(reservas.editar(UUID.fromString(identidad.getSubject()), id, solicitud));
    }
    @PatchMapping("/api/v1/reservas/{id}/cancelacion")
    public ResponseEntity<ReservaVista> cancelar(@AuthenticationPrincipal Jwt identidad, @PathVariable UUID id, @Valid @RequestBody VersionReserva solicitud) {
        return respuesta(reservas.cancelar(UUID.fromString(identidad.getSubject()), id, solicitud));
    }
    @PatchMapping("/api/v1/reservas/{id}/estado")
    public ResponseEntity<ReservaVista> decidir(@AuthenticationPrincipal Jwt identidad, @PathVariable UUID id, @Valid @RequestBody DecisionReserva solicitud) {
        return respuesta(reservas.decidir(UUID.fromString(identidad.getSubject()), id, solicitud));
    }
    @GetMapping("/interno/v1/reservas/{id}")
    public ResponseEntity<ReservaVista> obtenerParaFinanzas(@PathVariable UUID id) { return respuesta(reservas.obtenerParaFinanzas(id)); }
    private <T> ResponseEntity<T> respuesta(T resultado) { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(resultado); }
}
