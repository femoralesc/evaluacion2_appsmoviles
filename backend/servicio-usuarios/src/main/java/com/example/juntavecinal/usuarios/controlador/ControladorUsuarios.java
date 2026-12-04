package com.example.juntavecinal.usuarios.controlador;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.servicio.ServicioPerfiles;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
public class ControladorUsuarios {
    private final ServicioPerfiles perfiles;
    public ControladorUsuarios(ServicioPerfiles perfiles) { this.perfiles = perfiles; }
    @GetMapping("/api/v1/usuarios/actual")
    public ResponseEntity<PerfilPublico> obtenerPerfilActual(@AuthenticationPrincipal Jwt identidad) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(perfiles.obtenerPerfilActivo(UUID.fromString(identidad.getSubject())).obtenerPerfilPublico());
    }
    @GetMapping("/interno/v1/usuarios/{id}/autorizacion")
    public ResponseEntity<AutorizacionUsuario> obtenerAutorizacion(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(perfiles.obtenerPerfil(id).obtenerAutorizacion());
    }
}
