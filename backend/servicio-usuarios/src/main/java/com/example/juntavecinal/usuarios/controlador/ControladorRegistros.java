package com.example.juntavecinal.usuarios.controlador;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.servicio.ServicioRegistros;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/registros")
public class ControladorRegistros {
    private final ServicioRegistros registros;
    public ControladorRegistros(ServicioRegistros registros) { this.registros = registros; }
    @PostMapping
    public ResponseEntity<ResultadoRegistro> registrar(@Valid @RequestBody SolicitudRegistro solicitud) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(registros.registrar(solicitud));
    }
    @GetMapping
    public ResponseEntity<PaginaRegistros> pendientes(@AuthenticationPrincipal Jwt identidad, @RequestParam(defaultValue = "0") int pagina) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(registros.pendientes(UUID.fromString(identidad.getSubject()), pagina));
    }
    @PatchMapping("/{idUsuario}/decision")
    public ResponseEntity<RegistroVecino> decidir(@AuthenticationPrincipal Jwt identidad, @PathVariable UUID idUsuario,
        @Valid @RequestBody DecisionRegistro decision) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(registros.decidir(UUID.fromString(identidad.getSubject()), idUsuario, decision));
    }
}
