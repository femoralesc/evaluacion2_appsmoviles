package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.RepositorioPerfiles;
import com.example.juntavecinal.usuarios.servicio.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// Usa la conexión privada de Usuarios. Cada caso termina en ROLLBACK y no crea cuentas de Auth.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@EnabledIfEnvironmentVariable(named = "USUARIOS_PROBAR_REGISTROS_REALES", matches = "true")
@Transactional
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class PruebasPersistenciaRegistros {
    @Autowired private RepositorioPerfiles perfiles;
    @Autowired private ServicioRegistroPerfiles registros;
    @Autowired private ServicioPerfiles servicioPerfiles;
    @Autowired private JdbcTemplate base;
    @Autowired private EntityManager entidades;

    private Perfil crearPendiente() {
        var sufijo = UUID.randomUUID().toString().replace("-", "");
        return perfiles.saveAndFlush(Perfil.vecinoPendiente(UUID.randomUUID(), new SolicitudRegistro(
            "Prueba transaccional", "prueba." + sufijo, "prueba." + sufijo + "@example.invalid", "clave-solo-de-prueba")));
    }
    private UUID directiva() { return perfiles.buscarPorNombreUsuario("directiva").orElseThrow().obtenerIdUsuario(); }

    @Test void altaPendienteSePersisteYNoTieneAutorizacionActiva() {
        var perfil = crearPendiente();
        entidades.clear();
        var leido = perfiles.buscarPorIdUsuario(perfil.obtenerIdUsuario()).orElseThrow();
        assertEquals(EstadoRegistro.PENDIENTE, leido.obtenerEstadoRegistro());
        assertFalse(leido.obtenerAutorizacion().activo());
        assertThrows(FalloServicio.class, () -> servicioPerfiles.obtenerPerfilActivo(leido.obtenerIdUsuario()));
    }
    @Test void aprobacionPersisteResponsableFechaYVersionSinCambiarElRol() {
        var perfil = crearPendiente();
        var responsable = directiva();
        var decision = registros.decidir(responsable, perfil.obtenerIdUsuario(), new DecisionRegistro(EstadoRegistro.APROBADA, 0L, null));
        assertEquals(1, decision.version());
        var fila = base.queryForMap("select estado_registro, activo, rol, revisado_por, revisado_en from usuarios.perfiles where id_usuario=?", perfil.obtenerIdUsuario());
        assertEquals("APROBADA", fila.get("estado_registro"));
        assertEquals(true, fila.get("activo"));
        assertEquals("VECINO", fila.get("rol"));
        assertEquals(responsable, fila.get("revisado_por"));
        assertNotNull(fila.get("revisado_en"));
    }
    @Test void rechazoGuardaMotivoYNoPermiteOtraDecision() {
        var perfil = crearPendiente();
        registros.decidir(directiva(), perfil.obtenerIdUsuario(), new DecisionRegistro(EstadoRegistro.RECHAZADA, 0L, "Residencia no validada"));
        assertEquals("Residencia no validada", base.queryForObject("select motivo_rechazo from usuarios.perfiles where id_usuario=?", String.class, perfil.obtenerIdUsuario()));
        assertFalse(perfil.estaActivo());
        assertThrows(FalloServicio.class, () -> registros.decidir(directiva(), perfil.obtenerIdUsuario(), new DecisionRegistro(EstadoRegistro.APROBADA, 1L, null)));
    }
    @Test void escrituraConVersionAntiguaEsRechazadaPorPostgresqlYJpa() {
        var perfil = crearPendiente();
        entidades.detach(perfil);
        base.update("update usuarios.perfiles set version=version+1 where id_usuario=?", perfil.obtenerIdUsuario());
        perfil.decidirRegistro(EstadoRegistro.APROBADA, null, directiva());
        assertThrows(ObjectOptimisticLockingFailureException.class, () -> perfiles.saveAndFlush(perfil));
    }
    @Test void valoresPredeterminadosDeLaBaseBloqueanUnAltaNueva() {
        var sufijo = UUID.randomUUID().toString().replace("-", "");
        var id = UUID.randomUUID();
        base.update("insert into usuarios.perfiles(id_usuario,nombre_usuario,nombre,correo_autenticacion,rol) values(?,?,?,?, 'VECINO')",
            id, "prueba." + sufijo, "Prueba predeterminados", "prueba." + sufijo + "@example.invalid");
        var fila = base.queryForMap("select activo,estado_registro from usuarios.perfiles where id_usuario=?", id);
        assertEquals(false, fila.get("activo"));
        assertEquals("PENDIENTE", fila.get("estado_registro"));
    }
}
