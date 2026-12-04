package com.example.juntavecinal.reservas;

import com.example.juntavecinal.reservas.model.*;
import com.example.juntavecinal.reservas.repository.*;
import com.example.juntavecinal.reservas.servicio.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="avisos.entrega.habilitada=false")
@Transactional
@EnabledIfEnvironmentVariable(named="RESERVAS_PROBAR_CONEXION_REAL",matches="true")
class PruebasPersistenciaReservas {
    @Autowired private ServicioReservas servicio;
    @Autowired private RepositorioReservas repositorio;
    @Autowired private JdbcClient consultas;
    @Autowired private PlatformTransactionManager transacciones;
    @MockitoBean private RepositorioUsuarios usuarios;
    @MockitoSpyBean private RepositorioEventos eventos;
    private UUID persona;
    private LocalDate fecha;
    @BeforeEach void preparar() {
        persona=UUID.randomUUID();
        fecha=LocalDate.now(ZoneId.of("America/Santiago")).plusDays(365 + (int)(Math.random()*365));
        when(usuarios.obtenerAutorizacion(persona)).thenReturn(new AutorizacionUsuario(persona,"Prueba de integración",RolUsuario.VECINO,true));
    }
    private ReservaVista solicitar() { return servicio.solicitar(persona,new SolicitudReserva(fecha,LocalTime.of(9,0),"Prueba temporal de persistencia")); }
    private long eventosRegistrados() { return consultas.sql("select count(*) from reservas.eventos_pendientes").query(Long.class).single(); }

    @Test void guardaReservaEventoYVersionDentroDeLaTransaccion() {
        long antes=eventosRegistrados();
        var inicial=solicitar();
        assertEquals(0,inicial.version());
        var editada=servicio.editar(persona,inicial.id(),new EdicionReserva(fecha,LocalTime.of(11,0),"Motivo editado",0L));
        assertEquals(1,editada.version());
        var cancelada=servicio.cancelar(persona,inicial.id(),new VersionReserva(1L));
        assertEquals(2,cancelada.version());
        assertEquals(EstadoReserva.CANCELADA,cancelada.estado());
        assertEquals(antes+3,eventosRegistrados());
    }
    @Test void indicePostgresRechazaDosAprobacionesDelMismoBloque() {
        var primera=solicitar();
        var segunda=solicitar();
        var entidadUno=repositorio.findById(primera.id()).orElseThrow();
        entidadUno.cambiarEstado(EstadoReserva.APROBADA);
        repositorio.saveAndFlush(entidadUno);
        var entidadDos=repositorio.findById(segunda.id()).orElseThrow();
        entidadDos.cambiarEstado(EstadoReserva.APROBADA);
        assertThrows(DataIntegrityViolationException.class,()->repositorio.saveAndFlush(entidadDos));
    }
    @Test void jpaDetectaUnaVersionQueCambioEnPostgres() {
        var inicial=solicitar();
        consultas.sql("update reservas.solicitudes set motivo='Cambio concurrente de prueba' where id=:id")
            .param("id",inicial.id()).update();
        assertThrows(OptimisticLockingFailureException.class,()->servicio.editar(persona,inicial.id(),
            new EdicionReserva(fecha,LocalTime.of(11,0),"Cambio con versión antigua",0L)));
    }
    @Test void falloAlGuardarEventoRevierteTambienLaReserva() {
        long antes=repositorio.count(), eventosAntes=eventosRegistrados();
        doThrow(new IllegalStateException("Fallo de evento simulado")).when(eventos).registrar(any(),any(),any());
        var transaccionAislada=new TransactionTemplate(transacciones);
        transaccionAislada.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        assertThrows(InvalidDataAccessApiUsageException.class,()->transaccionAislada.execute(estado->solicitar()));
        assertEquals(antes,repositorio.count());
        assertEquals(eventosAntes,eventosRegistrados());
    }
    @Test void conexionSoloTieneAccesoAlEsquemaReservas() {
        var datos=consultas.sql("select current_user as identidad, "
            +"has_schema_privilege(current_user,'usuarios','USAGE') as usuarios, "
            +"has_schema_privilege(current_user,'reservas','USAGE') as reservas, "
            +"has_schema_privilege(current_user,'finanzas','USAGE') as finanzas").query().singleRow();
        assertEquals("conexion_reservas",datos.get("identidad"));
        assertEquals(false,datos.get("usuarios"));
        assertEquals(true,datos.get("reservas"));
        assertEquals(false,datos.get("finanzas"));
    }
}
