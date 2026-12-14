package com.example.juntavecinal.usuarios;
import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.RepositorioAvisos;
import com.example.juntavecinal.usuarios.servicio.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named="AVISOS_PROBAR_CONEXION_REAL",matches="true")
class PruebasPersistenciaAvisos {
    @Autowired private ServicioAvisos servicio;
    @Autowired private JdbcClient consultas;
    @Autowired private ObjectMapper conversor;
    @Autowired private PlatformTransactionManager transacciones;
    @MockitoSpyBean private RepositorioAvisos repositorio;
    private UUID vecino,directiva,tesoreria,inactivo;
    @BeforeEach void preparar() {
        vecino=crearPerfil("VECINO",true);directiva=crearPerfil("DIRECTIVA",true);
        tesoreria=crearPerfil("TESORERIA",true);inactivo=crearPerfil("DIRECTIVA",false);
    }
    private UUID crearPerfil(String rol,boolean activo) {
        UUID id=UUID.randomUUID();String nombre="prueba_"+id.toString().replace("-","");
        consultas.sql("insert into usuarios.perfiles(id_usuario,nombre_usuario,nombre,correo_autenticacion,rol,activo,estado_registro) values(:id,:usuario,'Prueba temporal',:correo,:rol,:activo,'APROBADA')")
            .param("id",id).param("usuario",nombre).param("correo",nombre+"@example.invalid").param("rol",rol).param("activo",activo).update();
        return id;
    }
    private SolicitudEvento reserva(TipoEventoAviso tipo,String estado) {
        return new SolicitudEvento(UUID.randomUUID(),tipo,conversor.valueToTree(Map.of("idReserva",UUID.randomUUID(),
            "idSolicitante",vecino,"idActor",directiva,"nombreSolicitante","Prueba temporal","fecha","2027-01-15","hora","09:00","motivo","Taller de prueba","estado",estado)));
    }
    private SolicitudEvento movimiento(UUID actor) {
        return new SolicitudEvento(UUID.randomUUID(),TipoEventoAviso.MOVIMIENTO_REGISTRADO,conversor.valueToTree(
            Map.of("idMovimiento",UUID.randomUUID(),"idActor",actor,"titulo","Gasto temporal","montoEnPesos",1000,"tipoMovimiento","GASTO")));
    }
    private Set<UUID> destinatariosDePrueba(UUID evento) {
        return new HashSet<>(consultas.sql("select id_destinatario from usuarios.avisos where id_evento=:evento and id_destinatario in (:personas)")
            .param("evento",evento).param("personas",List.of(vecino,directiva,tesoreria,inactivo)).query(UUID.class).list());
    }
    private long cantidad(UUID evento) {
        return consultas.sql("select count(*) from usuarios.avisos where id_evento=:evento").param("evento",evento).query(Long.class).single();
    }
    @Test void solicitudNotificaAlVecinoYDirectivaActiva() {
        var evento=reserva(TipoEventoAviso.RESERVA_SOLICITADA,"PENDIENTE");
        assertTrue(servicio.recibir("RESERVAS",evento).creado());
        assertEquals(Set.of(vecino,directiva),destinatariosDePrueba(evento.idEvento()));
    }
    @Test void aprobacionIncluyeATesoreriaYAlActor() {
        var evento=reserva(TipoEventoAviso.RESERVA_APROBADA,"APROBADA");servicio.recibir("RESERVAS",evento);
        assertEquals(Set.of(vecino,directiva,tesoreria),destinatariosDePrueba(evento.idEvento()));
    }
    @Test void pagoSoloNotificaAlSolicitanteYAlRegistrador() {
        var evento=new SolicitudEvento(UUID.randomUUID(),TipoEventoAviso.PAGO_REGISTRADO,conversor.valueToTree(Map.of(
            "idMovimiento",UUID.randomUUID(),"idActor",tesoreria,"titulo","Pago temporal","montoEnPesos",1000,"tipoMovimiento","INGRESO",
            "idReserva",UUID.randomUUID(),"idSolicitante",vecino)));
        servicio.recibir("FINANZAS",evento);
        assertEquals(Set.of(vecino,tesoreria),destinatariosDePrueba(evento.idEvento()));
    }
    @Test void reintentoNoDuplicaNiExpandeDestinatariosNuevos() {
        var evento=movimiento(tesoreria);servicio.recibir("FINANZAS",evento);long antes=cantidad(evento.idEvento());
        consultas.sql("update usuarios.perfiles set activo=true where id_usuario=:id").param("id",inactivo).update();
        assertFalse(servicio.recibir("FINANZAS",evento).creado());
        assertEquals(antes,cantidad(evento.idEvento()));
        assertEquals(Set.of(directiva,tesoreria),destinatariosDePrueba(evento.idEvento()));
    }
    @Test void destinatarioDirectoQueTambienTieneElRolRecibeUnSoloAviso() {
        var evento=movimiento(directiva);servicio.recibir("FINANZAS",evento);
        assertEquals(Set.of(directiva),destinatariosDePrueba(evento.idEvento()));
    }
    @Test void mismoIdentificadorConOtrosDatosProduce409() {
        var evento=movimiento(tesoreria);servicio.recibir("FINANZAS",evento);
        var otros=evento.datos().deepCopy();((tools.jackson.databind.node.ObjectNode)otros).put("montoEnPesos",2000);
        var error=assertThrows(FalloServicio.class,()->servicio.recibir("FINANZAS",new SolicitudEvento(evento.idEvento(),evento.tipoEvento(),otros)));
        assertEquals(409,error.obtenerEstado().value());
    }
    @Test void ordenDeCamposJsonNoCambiaLaIdentidadDelEvento() {
        var evento=movimiento(tesoreria);servicio.recibir("FINANZAS",evento);
        var reordenado=conversor.createObjectNode();var campos=new ArrayList<String>();evento.datos().propertyNames().forEach(campos::add);
        Collections.reverse(campos);campos.forEach(campo->reordenado.set(campo,evento.datos().get(campo)));
        assertFalse(servicio.recibir("FINANZAS",new SolicitudEvento(evento.idEvento(),evento.tipoEvento(),reordenado)).creado());
    }
    @Test void bandejasLecturasYPaginacionSeLimitanAlPropietario() {
        servicio.recibir("RESERVAS",reserva(TipoEventoAviso.RESERVA_SOLICITADA,"PENDIENTE"));
        servicio.recibir("RESERVAS",reserva(TipoEventoAviso.RESERVA_EDITADA,"PENDIENTE"));
        var primera=servicio.listar(vecino,0,1,false);var segunda=servicio.listar(vecino,1,1,false);
        assertEquals(2,primera.totalElementos());assertEquals(2,primera.noLeidos());
        assertNotEquals(primera.elementos().get(0).id(),segunda.elementos().get(0).id());
        UUID aviso=primera.elementos().get(0).id();
        assertEquals(404,assertThrows(FalloServicio.class,()->servicio.marcarLeido(tesoreria,aviso)).obtenerEstado().value());
        var leido=servicio.marcarLeido(vecino,aviso);
        assertNotNull(leido.leidoEn());assertEquals(leido.leidoEn(),servicio.marcarLeido(vecino,aviso).leidoEn());
        assertEquals(1,servicio.listar(vecino,0,20,true).totalElementos());
        assertEquals(1,servicio.marcarTodos(vecino).actualizados());assertEquals(0,servicio.marcarTodos(vecino).actualizados());
        assertEquals(0,servicio.listar(vecino,0,20,false).noLeidos());
        assertEquals(2,servicio.listar(directiva,0,20,false).noLeidos());
    }
    @Test void perfilInactivoNoPuedeConsultarLaBandeja() {
        assertEquals(403,assertThrows(FalloServicio.class,()->servicio.listar(inactivo,0,20,false)).obtenerEstado().value());
    }
    @Test void falloDeUnAvisoRevierteLaRecepcionCompleta() {
        var evento=movimiento(tesoreria);
        doReturn(List.of(tesoreria)).when(repositorio).resolverDestinatarios(any());
        doThrow(new IllegalStateException("Fallo de aviso simulado")).when(repositorio).guardarAviso(any(),any(),any(),any());
        var aislada=new TransactionTemplate(transacciones);aislada.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        var error=assertThrows(RuntimeException.class,()->aislada.execute(estado->servicio.recibir("FINANZAS",evento)));
        Throwable causa=error;while(causa.getCause()!=null) causa=causa.getCause();
        assertEquals("Fallo de aviso simulado",causa.getMessage());
        assertEquals(0,consultas.sql("select count(*) from usuarios.eventos_recibidos where id_evento=:id").param("id",evento.idEvento()).query(Long.class).single());
        assertEquals(0,cantidad(evento.idEvento()));
    }
}
