package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.configuracion.PropiedadesEntregaAvisos;
import com.example.juntavecinal.finanzas.repository.*;
import com.example.juntavecinal.finanzas.servicio.ServicioEntregaAvisos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="avisos.entrega.habilitada=false")
@Transactional
@EnabledIfEnvironmentVariable(named="AVISOS_PROBAR_CONEXION_REAL",matches="true")
class PruebasPersistenciaEntregas {
    @Autowired private JdbcClient consultas;
    @Autowired private RepositorioEntregas repositorio;
    @Autowired private PropiedadesEntregaAvisos propiedades;
    @MockitoBean private ClienteEntregaAvisos cliente;
    private ServicioEntregaAvisos servicio;
    private UUID evento;
    @BeforeEach void preparar() {
        evento=UUID.randomUUID();
        consultas.sql("insert into finanzas.eventos_pendientes(id_evento,tipo,datos,proximo_intento_en) values(:id,'MOVIMIENTO_REGISTRADO','{}','1900-01-01')")
            .param("id",evento).update();
        // La transacción del test revierte también los cambios del emisor.
        servicio=new ServicioEntregaAvisos(repositorio,cliente,propiedades);
    }
    private Map<String,Object> estado() {
        return consultas.sql("select intentos,entregado_en,proximo_intento_en>now() as pospuesto from finanzas.eventos_pendientes where id_evento=:id")
            .param("id",evento).query().singleRow();
    }
    @Test void confirmaLaEntregaSoloTrasUnaRespuestaValida() {
        assertTrue(servicio.entregarSiguiente());
        assertEquals(1,estado().get("intentos"));assertNotNull(estado().get("entregado_en"));
        assertTrue(repositorio.bloquearSiguiente(propiedades.maxIntentos()).filter(dato->dato.idEvento().equals(evento)).isEmpty());
    }
    @Test void falloSeConservaYUnReintentoPosteriorPuedeCompletarlo() {
        doThrow(new RestClientException("Indisponible")).doNothing().when(cliente).entregar(org.mockito.ArgumentMatchers.any());
        assertTrue(servicio.entregarSiguiente());
        assertEquals(1,estado().get("intentos"));assertNull(estado().get("entregado_en"));assertEquals(true,estado().get("pospuesto"));
        consultas.sql("update finanzas.eventos_pendientes set proximo_intento_en='1900-01-01' where id_evento=:id").param("id",evento).update();
        assertTrue(servicio.entregarSiguiente());
        assertEquals(2,estado().get("intentos"));assertNotNull(estado().get("entregado_en"));
    }
    @Test void eventosAgotadosQuedanGuardadosSinMasIntentosAutomaticos() {
        consultas.sql("update finanzas.eventos_pendientes set intentos=:maximo where id_evento=:id")
            .param("maximo",propiedades.maxIntentos()).param("id",evento).update();
        assertTrue(repositorio.bloquearSiguiente(propiedades.maxIntentos()).filter(dato->dato.idEvento().equals(evento)).isEmpty());
        assertNull(estado().get("entregado_en"));assertEquals(propiedades.maxIntentos(),estado().get("intentos"));
        verifyNoInteractions(cliente);
    }
    @Test void elGuionOperativoReprogramaUnEventoAgotado() throws Exception {
        consultas.sql("update finanzas.eventos_pendientes set intentos=:maximo where id_evento=:id")
            .param("maximo",propiedades.maxIntentos()).param("id",evento).update();
        String guion=java.nio.file.Files.readString(java.nio.file.Path.of("../supabase/operacion/ReprogramarEventoFinanzas.sql"));
        guion=guion.replaceFirst("'00000000-0000-0000-0000-000000000000'","'"+evento+"'");
        consultas.sql(guion).update();
        assertEquals(0,estado().get("intentos"));assertNull(estado().get("entregado_en"));
        assertTrue(servicio.entregarSiguiente());assertNotNull(estado().get("entregado_en"));
        assertEquals(1,estado().get("intentos"));
    }
}
