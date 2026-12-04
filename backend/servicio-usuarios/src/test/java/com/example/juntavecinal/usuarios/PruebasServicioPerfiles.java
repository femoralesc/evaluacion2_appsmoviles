package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.RepositorioPerfiles;
import com.example.juntavecinal.usuarios.servicio.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PruebasServicioPerfiles {
    private final RepositorioPerfiles repositorio = mock(RepositorioPerfiles.class);
    private final ServicioPerfiles servicio = new ServicioPerfiles(repositorio);
    @Test void perfilAusenteDevuelve404() {
        UUID id = UUID.randomUUID();
        when(repositorio.buscarPorIdUsuario(id)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(FalloServicio.class, () -> servicio.obtenerPerfil(id)).obtenerEstado());
    }
    @Test void perfilDesactivadoDevuelve403() {
        UUID id = UUID.randomUUID();
        when(repositorio.buscarPorIdUsuario(id)).thenReturn(Optional.of(new Perfil(id, "vecino", "Vecino", "prueba@example.invalid", RolUsuario.VECINO, false)));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(FalloServicio.class, () -> servicio.obtenerPerfilActivo(id)).obtenerEstado());
    }
    @Test void consultaInternaConservaLaMarcaDeDesactivacion() {
        UUID id = UUID.randomUUID();
        when(repositorio.buscarPorIdUsuario(id)).thenReturn(Optional.of(new Perfil(id, "vecino", "Vecino", "prueba@example.invalid", RolUsuario.VECINO, false)));
        assertFalse(servicio.obtenerPerfil(id).obtenerAutorizacion().activo());
    }
}
