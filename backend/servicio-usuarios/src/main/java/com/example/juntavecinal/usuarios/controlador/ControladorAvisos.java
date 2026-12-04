package com.example.juntavecinal.usuarios.controlador;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.servicio.ServicioAvisos;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.UUID;

@RestController
public class ControladorAvisos {
    private final ServicioAvisos avisos;
    public ControladorAvisos(ServicioAvisos avisos) { this.avisos=avisos; }
    @PostMapping("/interno/v1/avisos")
    public ResponseEntity<ConfirmacionEvento> recibir(Principal identidad,@Valid @RequestBody SolicitudEvento evento) {
        var resultado=avisos.recibir(identidad.getName(),evento);
        return ResponseEntity.status(resultado.creado()?HttpStatus.CREATED:HttpStatus.OK).cacheControl(CacheControl.noStore()).body(resultado);
    }
    @GetMapping("/api/v1/avisos")
    public ResponseEntity<BandejaAvisos> listar(@AuthenticationPrincipal Jwt identidad,
        @RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="20") int tamano,
        @RequestParam(defaultValue="false") boolean soloNoLeidos) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(avisos.listar(UUID.fromString(identidad.getSubject()),pagina,tamano,soloNoLeidos));
    }
    @PatchMapping("/api/v1/avisos/{id}/lectura")
    public ResponseEntity<AvisoVista> marcarLeido(@AuthenticationPrincipal Jwt identidad,@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(avisos.marcarLeido(UUID.fromString(identidad.getSubject()),id));
    }
    @PatchMapping("/api/v1/avisos/lectura")
    public ResponseEntity<ResultadoLectura> marcarTodos(@AuthenticationPrincipal Jwt identidad) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(avisos.marcarTodos(UUID.fromString(identidad.getSubject())));
    }
}
