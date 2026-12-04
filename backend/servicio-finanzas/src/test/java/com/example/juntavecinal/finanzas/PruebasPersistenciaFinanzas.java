package com.example.juntavecinal.finanzas;

import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.repository.*;
import com.example.juntavecinal.finanzas.servicio.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigInteger;
import java.sql.SQLException;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="avisos.entrega.habilitada=false")
@Transactional
@EnabledIfEnvironmentVariable(named="FINANZAS_PROBAR_CONEXION_REAL",matches="true")
class PruebasPersistenciaFinanzas {
    @Autowired private ServicioFinanzas servicio;
    @Autowired private ServicioRegistroContable registros;
    @Autowired private ServicioConsultasFinancieras resumenes;
    @Autowired private RepositorioMovimientos movimientos;
    @Autowired private JdbcClient consultas;
    @Autowired private PlatformTransactionManager transacciones;
    @MockitoBean private RepositorioUsuarios usuarios;
    @MockitoBean private RepositorioReservas reservas;
    @MockitoSpyBean private RepositorioEventos eventos;
    private UUID actor, clave, reserva, solicitante;
    private final SolicitudMovimiento solicitud=new SolicitudMovimiento("Gasto temporal", "Pruebas", 15000L, TipoMovimiento.GASTO);

    @BeforeEach void preparar() {
        actor=UUID.randomUUID(); clave=UUID.randomUUID(); reserva=UUID.randomUUID(); solicitante=UUID.randomUUID();
        when(usuarios.obtenerAutorizacion(actor)).thenReturn(new AutorizacionUsuario(actor,"Prueba de Finanzas",RolUsuario.TESORERIA,true));
        when(reservas.obtenerReserva(reserva)).thenReturn(new ReservaRemota(reserva,solicitante,"Prueba temporal",LocalDate.now().plusDays(30),LocalTime.of(9,0),EstadoReserva.APROBADA));
    }
    private DatosRegistro datos(UUID claveRegistro,UUID reservaRegistro,long monto,TipoMovimiento tipo,LocalDate fecha,String categoria) {
        return new DatosRegistro("Movimiento temporal",categoria,monto,fecha,tipo,reservaRegistro,actor,claveRegistro,"a".repeat(64),reservaRegistro==null?null:solicitante);
    }
    private long cantidadEventos() {
        return consultas.sql("select count(*) from finanzas.eventos_pendientes where datos->>'idActor'=:actor")
            .param("actor",actor.toString()).query(Long.class).single();
    }
    private void ejecutarConPuntoDeRestauracion(Runnable operacion) {
        var anidada=new TransactionTemplate(transacciones);
        anidada.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        anidada.executeWithoutResult(estado->operacion.run());
    }
    @Test void guardaMovimientoYEventoEnLaMismaTransaccion() {
        var resultado=servicio.registrarMovimiento(actor,clave,solicitud);
        assertTrue(resultado.creado());
        assertEquals(15000,resultado.movimiento().montoEnPesos());
        var evento=consultas.sql("select tipo, datos->>'idMovimiento' as movimiento from finanzas.eventos_pendientes where datos->>'idActor'=:actor")
            .param("actor",actor.toString()).query().singleRow();
        assertEquals("MOVIMIENTO_REGISTRADO",evento.get("tipo"));
        assertEquals(resultado.movimiento().id().toString(),evento.get("movimiento"));
    }
    @Test void repetirUnaClaveNoDuplicaMovimientoNiEventoEnPostgres() {
        var primero=servicio.registrarMovimiento(actor,clave,solicitud);
        var segundo=servicio.registrarMovimiento(actor,clave,solicitud);
        assertFalse(segundo.creado());
        assertEquals(primero.movimiento().id(),segundo.movimiento().id());
        assertEquals(1,cantidadEventos());
        // Fuerza también la rama INSERT ON CONFLICT, sin la consulta previa del servicio.
        var existente=movimientos.buscarPorClave(actor,clave).orElseThrow();
        var datos=new DatosRegistro(existente.titulo(),existente.categoria(),existente.montoEnPesos(),existente.fecha(),existente.tipo(),null,actor,clave,existente.huellaSolicitud(),null);
        assertFalse(registros.registrar(datos).creado());
        assertEquals(1,cantidadEventos());
    }
    @Test void otraHuellaConLaMismaClaveProduceConflicto() {
        servicio.registrarMovimiento(actor,clave,solicitud);
        var error=assertThrows(FalloServicio.class,()->servicio.registrarMovimiento(actor,clave,new SolicitudMovimiento("Otro gasto","Pruebas",10L,TipoMovimiento.GASTO)));
        assertEquals(409,error.obtenerEstado().value());
        assertEquals(1,cantidadEventos());
    }
    @Test void postgresImpidePagarDosVecesLaReservaConClavesDistintas() {
        var pago=servicio.registrarPago(actor,reserva,clave,new SolicitudPago(20000L));
        assertEquals(TipoMovimiento.INGRESO,pago.movimiento().tipo());
        var error=assertThrows(DataIntegrityViolationException.class,()->ejecutarConPuntoDeRestauracion(
            ()->servicio.registrarPago(actor,reserva,UUID.randomUUID(),new SolicitudPago(20000L))));
        assertEquals("23505",((SQLException)error.getMostSpecificCause()).getSQLState());
        assertTrue(movimientos.existePago(reserva));
        assertEquals(1,cantidadEventos());
        assertEquals(solicitante.toString(),consultas.sql("select datos->>'idSolicitante' from finanzas.eventos_pendientes where datos->>'idActor'=:actor")
            .param("actor",actor.toString()).query(String.class).single());
    }
    @Test void laBaseRechazaMontosNoPositivosAunqueSeOmitaElFormulario() {
        var error=assertThrows(DataIntegrityViolationException.class,()->ejecutarConPuntoDeRestauracion(
            ()->movimientos.insertarSiAusente(datos(clave,null,0,TipoMovimiento.GASTO,LocalDate.now(),"Pruebas"))));
        assertEquals("23514",((SQLException)error.getMostSpecificCause()).getSQLState());
    }
    @Test void unPagoNoPuedeRegistrarseComoGastoEnLaBase() {
        var error=assertThrows(DataIntegrityViolationException.class,()->ejecutarConPuntoDeRestauracion(
            ()->movimientos.insertarSiAusente(datos(clave,reserva,100,TipoMovimiento.GASTO,LocalDate.now(),"Pruebas"))));
        assertEquals("23514",((SQLException)error.getMostSpecificCause()).getSQLState());
    }
    @Test void laConexionAislaEsquemasYNoPermiteEditarNiBorrarElLibro() {
        var permisos=consultas.sql("select current_user as identidad, has_schema_privilege(current_user,'finanzas','USAGE') as finanzas, "
            +"has_schema_privilege(current_user,'usuarios','USAGE') as usuarios, has_schema_privilege(current_user,'reservas','USAGE') as reservas, "
            +"has_table_privilege(current_user,'finanzas.movimientos','UPDATE') as editar, has_table_privilege(current_user,'finanzas.movimientos','DELETE') as borrar")
            .query().singleRow();
        assertEquals("conexion_finanzas",permisos.get("identidad"));
        assertEquals(true,permisos.get("finanzas"));
        for(String permiso:new String[]{"usuarios","reservas","editar","borrar"}) assertEquals(false,permisos.get(permiso));
        var error=assertThrows(DataAccessException.class,()->ejecutarConPuntoDeRestauracion(
            ()->consultas.sql("update finanzas.movimientos set titulo='Cambio prohibido' where false").update()));
        assertEquals("42501",((SQLException)error.getMostSpecificCause()).getSQLState());
    }
    @Test void sumasExactasNoDesbordanLongYRespetanElMes() {
        YearMonth mes=YearMonth.of(1901,4);
        String categoria="Prueba-"+actor;
        var antes=movimientos.sumarMes(mes);
        for(int indice=0;indice<2;indice++) registros.registrar(datos(UUID.randomUUID(),null,Long.MAX_VALUE,TipoMovimiento.INGRESO,mes.atDay(1),categoria));
        registros.registrar(datos(UUID.randomUUID(),null,500,TipoMovimiento.GASTO,mes.atEndOfMonth(),categoria));
        registros.registrar(datos(UUID.randomUUID(),null,999,TipoMovimiento.INGRESO,mes.plusMonths(1).atDay(1),categoria));
        var resumen=resumenes.resumir(mes,RolUsuario.VECINO);
        var ingresos=BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO);
        assertEquals(antes.ingresos().add(ingresos),resumen.totalIngresos());
        assertEquals(antes.gastos().add(BigInteger.valueOf(500)),resumen.totalGastos());
        assertEquals(ingresos,resumen.ingresosPorCategoria().get(categoria));
        assertEquals(resumen.totalIngresos().subtract(resumen.totalGastos()),resumen.saldo());
        assertFalse(resumen.puedeVerDetalle());
    }
    @Test void paginacionTieneConteoCompletoYNoRepiteRegistros() {
        YearMonth mes=YearMonth.of(1901,5);
        long antes=movimientos.contarMes(mes);
        for(int indice=0;indice<3;indice++) registros.registrar(datos(UUID.randomUUID(),null,100,TipoMovimiento.GASTO,mes.atDay(1),"Pruebas"));
        var primera=resumenes.listar(mes,0,2);
        var segunda=resumenes.listar(mes,1,2);
        assertEquals(antes+3,primera.totalElementos());
        assertEquals(2,primera.elementos().size());
        var identificadores=new java.util.HashSet<UUID>();
        primera.elementos().forEach(elemento->assertTrue(identificadores.add(elemento.id())));
        segunda.elementos().forEach(elemento->assertTrue(identificadores.add(elemento.id())));
        assertEquals(Math.min(4,antes+3),identificadores.size());
    }
    @Test void falloDelEventoRevierteTambienElMovimiento() {
        doThrow(new IllegalStateException("Fallo de evento simulado")).when(eventos).registrar(any(),any());
        var aislada=new TransactionTemplate(transacciones);
        aislada.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        var error=assertThrows(RuntimeException.class,()->aislada.execute(estado->servicio.registrarMovimiento(actor,clave,solicitud)));
        Throwable causa=error;
        while(causa.getCause()!=null) causa=causa.getCause();
        assertEquals("Fallo de evento simulado",causa.getMessage());
        assertTrue(movimientos.buscarPorClave(actor,clave).isEmpty());
        assertEquals(0,cantidadEventos());
    }
}
