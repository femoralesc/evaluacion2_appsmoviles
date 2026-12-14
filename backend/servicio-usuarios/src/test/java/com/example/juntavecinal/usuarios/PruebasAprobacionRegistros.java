package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.RepositorioPerfiles;
import com.example.juntavecinal.usuarios.servicio.*;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PruebasAprobacionRegistros {
    private final UUID directiva = UUID.randomUUID();
    private final UUID vecino = UUID.randomUUID();
    private final RepositorioPerfiles perfiles = mock(RepositorioPerfiles.class);
    private final ServicioRegistroPerfiles servicio = new ServicioRegistroPerfiles(perfiles);
    private Perfil pendiente;
    @BeforeEach void preparar() {
        pendiente = Perfil.vecinoPendiente(vecino, new SolicitudRegistro("Persona", "persona", "persona@example.invalid", "clave-larga-prueba"));
        when(perfiles.buscarPorIdUsuario(vecino)).thenReturn(Optional.of(pendiente));
        when(perfiles.buscarPorIdUsuario(directiva)).thenReturn(Optional.of(new Perfil(directiva, "directiva", "Directiva", "directiva@example.invalid", RolUsuario.DIRECTIVA, true)));
        when(perfiles.saveAndFlush(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
    }
    @Test void directivaApruebaYHabilitaAlVecino() {
        var resultado = servicio.decidir(directiva, vecino, new DecisionRegistro(EstadoRegistro.APROBADA, 0L, null));
        assertEquals(EstadoRegistro.APROBADA, resultado.estado());
        assertTrue(pendiente.estaActivo());
        assertEquals(RolUsuario.VECINO, pendiente.obtenerPerfilPublico().rol());
    }
    @Test void rechazoMantieneBloqueadoYEsFinal() {
        servicio.decidir(directiva, vecino, new DecisionRegistro(EstadoRegistro.RECHAZADA, 0L, "No se pudo verificar residencia"));
        assertFalse(pendiente.estaActivo());
        assertEquals(HttpStatus.CONFLICT, assertThrows(FalloServicio.class, () -> servicio.decidir(directiva, vecino,
            new DecisionRegistro(EstadoRegistro.APROBADA, 0L, null))).obtenerEstado());
    }
    @Test void rechazoExigeMotivo() {
        assertThrows(FalloServicio.class, () -> servicio.decidir(directiva, vecino, new DecisionRegistro(EstadoRegistro.RECHAZADA, 0L, " ")));
        assertEquals(EstadoRegistro.PENDIENTE, pendiente.obtenerEstadoRegistro());
    }
    @Test void versionAntiguaNoPuedeDecidir() {
        assertEquals(HttpStatus.CONFLICT, assertThrows(FalloServicio.class, () -> servicio.decidir(directiva, vecino,
            new DecisionRegistro(EstadoRegistro.APROBADA, 2L, null))).obtenerEstado());
        verify(perfiles, never()).saveAndFlush(any());
    }
    @Test void vecinoYTesoreroNoPuedenAprobarAunqueLoPidanDirectamente() {
        for(var rol : List.of(RolUsuario.VECINO, RolUsuario.TESORERIA)) {
            when(perfiles.buscarPorIdUsuario(directiva)).thenReturn(Optional.of(new Perfil(directiva, "persona", "Persona", "persona@example.invalid", rol, true)));
            assertEquals(HttpStatus.FORBIDDEN, assertThrows(FalloServicio.class, () -> servicio.decidir(directiva, vecino,
                new DecisionRegistro(EstadoRegistro.APROBADA, 0L, null))).obtenerEstado());
        }
        verify(perfiles, never()).saveAndFlush(any());
    }
    @Test void directivaInactivaNoPuedeAprobar() {
        when(perfiles.buscarPorIdUsuario(directiva)).thenReturn(Optional.of(new Perfil(directiva, "directiva", "Directiva", "directiva@example.invalid", RolUsuario.DIRECTIVA, false)));
        assertThrows(FalloServicio.class, () -> servicio.decidir(directiva, vecino, new DecisionRegistro(EstadoRegistro.APROBADA, 0L, null)));
    }
}
