package com.example.juntavecinal.usuarios.controlador;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.servicio.ServicioSesiones;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/sesiones")
public class ControladorSesiones {
    private final ServicioSesiones sesiones;
    public ControladorSesiones(ServicioSesiones sesiones) { this.sesiones = sesiones; }
    @PostMapping public ResponseEntity<SesionIniciada> iniciarSesion(@Valid @RequestBody SolicitudAcceso solicitud) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sesiones.iniciarSesion(solicitud));
    }
    @PostMapping("/renovaciones")
    public ResponseEntity<SesionIniciada> renovarSesion(@Valid @RequestBody SolicitudRenovacion solicitud) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sesiones.renovarSesion(solicitud));
    }
    @DeleteMapping("/actual")
    public ResponseEntity<Void> cerrarSesion(@AuthenticationPrincipal Jwt identidad) {
        sesiones.cerrarSesion(identidad.getTokenValue());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
