package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.repository.*;
import com.example.juntavecinal.finanzas.servicio.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PruebasServicioFinanzas {
    private final UUID actor=UUID.randomUUID(), clave=UUID.randomUUID(), idReserva=UUID.randomUUID(), solicitante=UUID.randomUUID();
    private final RepositorioUsuarios usuarios=mock(RepositorioUsuarios.class);
    private final RepositorioReservas reservas=mock(RepositorioReservas.class);
    private final RepositorioMovimientos movimientos=mock(RepositorioMovimientos.class);
    private final RepositorioEventos eventos=mock(RepositorioEventos.class);
    private final GeneradorHuellas huellas=new GeneradorHuellas(new ObjectMapper());
    private final ServicioRegistroContable registros=new ServicioRegistroContable(movimientos,eventos);
    private final ServicioConsultasFinancieras consultas=mock(ServicioConsultasFinancieras.class);
    private final Clock reloj=Clock.fixed(Instant.parse("2026-12-04T01:00:00Z"),ZoneOffset.UTC);
    private final ServicioFinanzas servicio=new ServicioFinanzas(usuarios,reservas,movimientos,registros,consultas,huellas,reloj);
    private final SolicitudMovimiento solicitud=new SolicitudMovimiento(" Agua "," Servicios ",15000L,TipoMovimiento.GASTO);
    @BeforeEach void preparar() {
        when(usuarios.obtenerAutorizacion(actor)).thenReturn(new AutorizacionUsuario(actor,"Tesorería",RolUsuario.TESORERIA,true));
        when(reservas.obtenerReserva(idReserva)).thenReturn(new ReservaRemota(idReserva,solicitante,"Taller",LocalDate.of(2026,12,10),LocalTime.of(9,0),EstadoReserva.APROBADA));
        when(movimientos.buscarPorClave(actor,clave)).thenReturn(Optional.empty());
        when(movimientos.insertarSiAusente(any())).thenAnswer(invocacion->Optional.of(crearMovimiento(invocacion.getArgument(0))));
    }
    private MovimientoFinanciero crearMovimiento(DatosRegistro datos) {
        return new MovimientoFinanciero(UUID.randomUUID(),datos.titulo(),datos.categoria(),datos.montoEnPesos(),datos.fecha(),
            datos.tipo(),datos.idReserva(),datos.idRegistrador(),datos.claveIdempotencia(),datos.huellaSolicitud(),reloj.instant());
    }
    private void usarRol(RolUsuario rol) { when(usuarios.obtenerAutorizacion(actor)).thenReturn(new AutorizacionUsuario(actor,"Perfil",rol,true)); }
    private MovimientoFinanciero existente(String huella) {
        return crearMovimiento(new DatosRegistro("Agua","Servicios",15000,LocalDate.of(2026,12,3),TipoMovimiento.GASTO,null,actor,clave,huella,null));
    }
    @Test void registraUnGastoConFechaDeChileYEvento() {
        var resultado=servicio.registrarMovimiento(actor,clave,solicitud);
        assertTrue(resultado.creado());
        assertEquals("Agua",resultado.movimiento().titulo());
        assertEquals(LocalDate.of(2026,12,3),resultado.movimiento().fecha());
        assertEquals(actor,resultado.movimiento().idRegistrador());
        verify(eventos).registrar(any(),isNull());
    }
    @Test void vecinoNoPuedeRegistrar() {
        usarRol(RolUsuario.VECINO);
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(FalloServicio.class,()->servicio.registrarMovimiento(actor,clave,solicitud)).obtenerEstado());
        verifyNoInteractions(movimientos,eventos);
    }
    @Test void directivaNoPuedeRegistrarPagos() {
        usarRol(RolUsuario.DIRECTIVA);
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(FalloServicio.class,()->servicio.registrarPago(actor,idReserva,clave,new SolicitudPago(1000L))).obtenerEstado());
        verifyNoInteractions(reservas,movimientos,eventos);
    }
    @Test void exigeMontoPositivo() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(FalloServicio.class,()->servicio.registrarMovimiento(actor,clave,new SolicitudMovimiento("Agua","Servicios",0L,TipoMovimiento.GASTO))).obtenerEstado());
    }
    @Test void exigeClaveDeReintento() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(FalloServicio.class,()->servicio.registrarMovimiento(actor,null,solicitud)).obtenerEstado());
    }
    @Test void mismoContenidoDevuelveRegistroSinCrearOtroEvento() {
        var previo=existente(huellas.movimiento(solicitud));
        when(movimientos.buscarPorClave(actor,clave)).thenReturn(Optional.of(previo));
        var resultado=servicio.registrarMovimiento(actor,clave,solicitud);
        assertFalse(resultado.creado());
        assertEquals(previo.id(),resultado.movimiento().id());
        verify(movimientos,never()).insertarSiAusente(any());
        verifyNoInteractions(eventos);
    }
    @Test void mismaClaveConOtroContenidoProduce409() {
        when(movimientos.buscarPorClave(actor,clave)).thenReturn(Optional.of(existente("b".repeat(64))));
        assertEquals(HttpStatus.CONFLICT,assertThrows(FalloServicio.class,()->servicio.registrarMovimiento(actor,clave,solicitud)).obtenerEstado());
        verifyNoInteractions(eventos);
    }
    @Test void resuelveElConflictoDeClaveDespuesDeLaComprobacionInicial() {
        var previo=existente(huellas.movimiento(solicitud));
        when(movimientos.buscarPorClave(actor,clave)).thenReturn(Optional.empty(),Optional.of(previo));
        doReturn(Optional.empty()).when(movimientos).insertarSiAusente(any());
        assertFalse(servicio.registrarMovimiento(actor,clave,solicitud).creado());
        verifyNoInteractions(eventos);
    }
    @Test void soloPagaReservasAprobadas() {
        when(reservas.obtenerReserva(idReserva)).thenReturn(new ReservaRemota(idReserva,solicitante,"Taller",LocalDate.of(2026,12,10),LocalTime.of(9,0),EstadoReserva.PENDIENTE));
        assertEquals(HttpStatus.CONFLICT,assertThrows(FalloServicio.class,()->servicio.registrarPago(actor,idReserva,clave,new SolicitudPago(15000L))).obtenerEstado());
        verify(movimientos,never()).insertarSiAusente(any());
    }
    @Test void pagoEsUnIngresoConReservaYSolicitanteEnElEvento() {
        var resultado=servicio.registrarPago(actor,idReserva,clave,new SolicitudPago(15000L));
        assertEquals(TipoMovimiento.INGRESO,resultado.movimiento().tipo());
        assertEquals(idReserva,resultado.movimiento().idReserva());
        verify(eventos).registrar(any(),eq(solicitante));
    }
    @Test void tituloDelPagoRespetaElLimiteConUnicode() {
        when(reservas.obtenerReserva(idReserva)).thenReturn(new ReservaRemota(idReserva,solicitante,"🟢".repeat(150),LocalDate.of(2026,12,10),LocalTime.of(9,0),EstadoReserva.APROBADA));
        String titulo=servicio.registrarPago(actor,idReserva,clave,new SolicitudPago(15000L)).movimiento().titulo();
        assertEquals(120,titulo.codePointCount(0,titulo.length()));
    }
    @Test void vecinoNoPuedeVerDetalleFinanciero() {
        usarRol(RolUsuario.VECINO);
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(FalloServicio.class,()->servicio.listarMovimientos(actor,YearMonth.of(2026,12),0,20)).obtenerEstado());
        verifyNoInteractions(consultas);
    }
    @Test void directivaPuedeVerDetalle() {
        usarRol(RolUsuario.DIRECTIVA);
        when(consultas.listar(any(),anyInt(),anyInt())).thenReturn(new PaginaResultados<>(List.of(),0,20,0));
        assertEquals(0,servicio.listarMovimientos(actor,YearMonth.of(2026,12),0,20).totalElementos());
    }
    @Test void vecinoSoloConsultaElPagoDeSuReserva() {
        usarRol(RolUsuario.VECINO);
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(FalloServicio.class,()->servicio.obtenerEstadoPago(actor,idReserva)).obtenerEstado());
        verify(movimientos,never()).existePago(any());
    }
    @Test void pagoPropioSoloExponeElEstado() {
        usarRol(RolUsuario.VECINO);
        when(reservas.obtenerReserva(idReserva)).thenReturn(new ReservaRemota(idReserva,actor,"Taller",LocalDate.of(2026,12,10),LocalTime.of(9,0),EstadoReserva.APROBADA));
        when(movimientos.existePago(idReserva)).thenReturn(true);
        assertTrue(servicio.obtenerEstadoPago(actor,idReserva).pagada());
    }
    @Test void caidaDeReservasNoGeneraUnPago() {
        when(reservas.obtenerReserva(idReserva)).thenThrow(FalloServicio.dependenciaNoDisponible());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(FalloServicio.class,()->servicio.registrarPago(actor,idReserva,clave,new SolicitudPago(15000L))).obtenerEstado());
        verify(movimientos,never()).insertarSiAusente(any());
        verifyNoInteractions(eventos);
    }
    @Test void falloDeEventoSePropagaParaRevertirLaTransaccion() {
        doThrow(new IllegalStateException("fallo simulado")).when(eventos).registrar(any(),any());
        assertThrows(IllegalStateException.class,()->servicio.registrarMovimiento(actor,clave,solicitud));
    }
}
