package com.example.juntavecinal.reservas;
import com.example.juntavecinal.reservas.model.*;
import com.example.juntavecinal.reservas.repository.*;
import com.example.juntavecinal.reservas.servicio.*;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PruebasServicioReservas {
    private final UUID vecino = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();
    private final LocalDate fecha = LocalDate.of(2026,12,10);
    private final RepositorioReservas repositorio = mock(RepositorioReservas.class);
    private final RepositorioUsuarios usuarios = mock(RepositorioUsuarios.class);
    private final RepositorioEventos eventos = mock(RepositorioEventos.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
    private final ServicioReservas servicio = new ServicioReservas(repositorio, usuarios, eventos, reloj);
    private Reserva reserva;
    @BeforeEach void preparar() {
        when(usuarios.obtenerAutorizacion(vecino)).thenReturn(new AutorizacionUsuario(vecino, "Vecino", RolUsuario.VECINO, true));
        reserva = new Reserva(vecino, "Vecino", fecha, LocalTime.of(9,0), "Reunión", reloj.instant());
        ReflectionTestUtils.setField(reserva, "id", id);
        when(repositorio.findById(id)).thenReturn(Optional.of(reserva));
        when(repositorio.saveAndFlush(any())).thenAnswer(invocacion -> {
            Reserva guardada = invocacion.getArgument(0);
            if (guardada.obtenerId() == null) ReflectionTestUtils.setField(guardada, "id", UUID.randomUUID());
            return guardada;
        });
    }
    private void usarRol(RolUsuario rol) {
        when(usuarios.obtenerAutorizacion(vecino)).thenReturn(new AutorizacionUsuario(vecino, "Perfil", rol, true));
    }
    private void exigirEstado(HttpStatus esperado, org.junit.jupiter.api.function.Executable accion) {
        assertEquals(esperado, assertThrows(FalloServicio.class, accion).obtenerEstado());
    }
    @Test void solicitudUsaLaIdentidadVerificadaYGeneraEvento() {
        var vista = servicio.solicitar(vecino, new SolicitudReserva(fecha, LocalTime.of(9,0), " Taller "));
        assertEquals(vecino, vista.idSolicitante());
        assertEquals("Vecino", vista.nombreSolicitante());
        assertEquals("Taller", vista.motivo());
        assertEquals(EstadoReserva.PENDIENTE, vista.estado());
        verify(eventos).registrar(eq(TipoEventoReserva.RESERVA_SOLICITADA), eq(vista), eq(vecino));
    }
    @Test void tesoreriaNoPuedeSolicitar() {
        usarRol(RolUsuario.TESORERIA);
        exigirEstado(HttpStatus.FORBIDDEN, () -> servicio.solicitar(vecino, new SolicitudReserva(fecha, LocalTime.of(9,0), "Taller")));
        verifyNoInteractions(repositorio, eventos);
    }
    @Test void rechazaFechaPasada() {
        exigirEstado(HttpStatus.BAD_REQUEST, () -> servicio.solicitar(vecino, new SolicitudReserva(LocalDate.of(2026,12,2), LocalTime.of(9,0), "Taller")));
        verifyNoInteractions(eventos);
    }
    @Test void rechazaBloqueNoPermitido() {
        exigirEstado(HttpStatus.BAD_REQUEST, () -> servicio.solicitar(vecino, new SolicitudReserva(fecha, LocalTime.of(10,0), "Taller")));
    }
    @Test void rechazaMotivoVacio() {
        exigirEstado(HttpStatus.BAD_REQUEST, () -> servicio.solicitar(vecino, new SolicitudReserva(fecha, LocalTime.of(9,0), " ")));
    }
    @Test void rechazaBloqueYaAprobado() {
        when(repositorio.existeEnBloque(fecha, LocalTime.of(9,0), EstadoReserva.APROBADA)).thenReturn(true);
        exigirEstado(HttpStatus.CONFLICT, () -> servicio.solicitar(vecino, new SolicitudReserva(fecha, LocalTime.of(9,0), "Taller")));
    }
    @Test void vecinoSoloListaSusPropiasReservas() {
        when(repositorio.listarPorSolicitante(eq(vecino), any())).thenReturn(new PageImpl<>(List.of(reserva)));
        assertEquals(1, servicio.listar(vecino,0,20).totalElementos());
        verify(repositorio, never()).findAll(any(Pageable.class));
    }
    @Test void directivaListaTodasLasReservas() {
        usarRol(RolUsuario.DIRECTIVA);
        when(repositorio.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(reserva)));
        assertEquals(1, servicio.listar(vecino,0,20).totalElementos());
    }
    @Test void rechazaPaginaInvalida() {
        exigirEstado(HttpStatus.BAD_REQUEST, () -> servicio.listar(vecino,-1,20));
        exigirEstado(HttpStatus.BAD_REQUEST, () -> servicio.listar(vecino,0,101));
    }
    @Test void editarOtraPersonaNoSeAutorizaPorCoincidirElNombre() {
        ReflectionTestUtils.setField(reserva, "idSolicitante", UUID.randomUUID());
        exigirEstado(HttpStatus.NOT_FOUND, () -> servicio.editar(vecino,id,new EdicionReserva(fecha,LocalTime.of(11,0),"Otro",0L)));
        verifyNoInteractions(eventos);
    }
    @Test void edicionExigeVersionVigente() {
        exigirEstado(HttpStatus.CONFLICT, () -> servicio.editar(vecino,id,new EdicionReserva(fecha,LocalTime.of(11,0),"Otro",1L)));
    }
    @Test void editaUnaPendientePropia() {
        var vista = servicio.editar(vecino,id,new EdicionReserva(fecha,LocalTime.of(11,0)," Taller ",0L));
        assertEquals(LocalTime.of(11,0), vista.hora());
        verify(eventos).registrar(eq(TipoEventoReserva.RESERVA_EDITADA), eq(vista), eq(vecino));
    }
    @Test void cancelaUnaPendientePropia() {
        assertEquals(EstadoReserva.CANCELADA, servicio.cancelar(vecino,id,new VersionReserva(0L)).estado());
    }
    @Test void noEditaReservasFinalizadas() {
        reserva.cambiarEstado(EstadoReserva.APROBADA);
        exigirEstado(HttpStatus.CONFLICT, () -> servicio.cancelar(vecino,id,new VersionReserva(0L)));
    }
    @Test void vecinoNoPuedeAprobar() {
        exigirEstado(HttpStatus.FORBIDDEN, () -> servicio.decidir(vecino,id,new DecisionReserva(EstadoReserva.APROBADA,0L)));
    }
    @Test void directivaApruebaYGeneraEvento() {
        usarRol(RolUsuario.DIRECTIVA);
        var vista = servicio.decidir(vecino,id,new DecisionReserva(EstadoReserva.APROBADA,0L));
        assertEquals(EstadoReserva.APROBADA, vista.estado());
        verify(eventos).registrar(eq(TipoEventoReserva.RESERVA_APROBADA), eq(vista), eq(vecino));
    }
    @Test void directivaNoPuedeCancelarComoDecision() {
        usarRol(RolUsuario.DIRECTIVA);
        exigirEstado(HttpStatus.BAD_REQUEST, () -> servicio.decidir(vecino,id,new DecisionReserva(EstadoReserva.CANCELADA,0L)));
    }
    @Test void disponibilidadSoloContieneBloquesYNoPersonas() {
        when(repositorio.listarHorasPorEstado(fecha,EstadoReserva.APROBADA)).thenReturn(List.of(LocalTime.of(9,0)));
        var resultado = servicio.obtenerDisponibilidad(vecino,fecha);
        assertEquals(6, resultado.bloques().size());
        assertFalse(resultado.bloques().get(0).disponible());
        assertTrue(resultado.bloques().get(1).disponible());
    }
    @Test void caidaDeUsuariosImpideEscrituras() {
        when(usuarios.obtenerAutorizacion(vecino)).thenThrow(FalloServicio.dependenciaNoDisponible());
        exigirEstado(HttpStatus.SERVICE_UNAVAILABLE, () -> servicio.solicitar(vecino,new SolicitudReserva(fecha,LocalTime.of(9,0),"Taller")));
        verifyNoInteractions(repositorio,eventos);
    }
}
