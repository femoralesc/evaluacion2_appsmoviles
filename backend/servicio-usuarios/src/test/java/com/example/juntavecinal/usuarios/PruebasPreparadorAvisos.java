package com.example.juntavecinal.usuarios;
import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.servicio.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PruebasPreparadorAvisos {
    private final ObjectMapper conversor=new ObjectMapper();
    private final UUID vecino=UUID.randomUUID(),actor=UUID.randomUUID();
    private PreparacionAviso preparar(String origen,TipoEventoAviso tipo,Map<String,Object> datos) {
        try(var fabrica=Validation.buildDefaultValidatorFactory()) {
            return new PreparadorAvisos(conversor,fabrica.getValidator()).preparar(origen,
                new SolicitudEvento(UUID.randomUUID(),tipo,conversor.valueToTree(datos)));
        }
    }
    private Map<String,Object> reserva(String estado) {
        return new HashMap<>(Map.of("idReserva",UUID.randomUUID(),"idSolicitante",vecino,"idActor",actor,
            "nombreSolicitante","Vecino","fecha","2027-01-15","hora","09:00","motivo","Taller","estado",estado));
    }
    private Map<String,Object> movimiento() {
        return new HashMap<>(Map.of("idMovimiento",UUID.randomUUID(),"idActor",actor,"titulo","Servicios","montoEnPesos",1000,"tipoMovimiento","GASTO"));
    }
    @ParameterizedTest
    @CsvSource({"RESERVA_SOLICITADA,PENDIENTE,DIRECTIVA","RESERVA_EDITADA,PENDIENTE,DIRECTIVA","RESERVA_CANCELADA,CANCELADA,DIRECTIVA","RESERVA_APROBADA,APROBADA,TESORERIA"})
    void resuelveDestinatariosDeReservas(TipoEventoAviso tipo,String estado,RolUsuario rol) {
        var resultado=preparar("RESERVAS",tipo,reserva(estado));
        assertTrue(resultado.destinatariosDirectos().contains(vecino));
        assertEquals(Set.of(rol),resultado.roles());
        assertEquals(tipo==TipoEventoAviso.RESERVA_APROBADA,resultado.destinatariosDirectos().contains(actor));
    }
    @Test void rechazoNotificaAlSolicitanteYAlActor() {
        var resultado=preparar("RESERVAS",TipoEventoAviso.RESERVA_RECHAZADA,reserva("RECHAZADA"));
        assertEquals(Set.of(vecino,actor),resultado.destinatariosDirectos()); assertTrue(resultado.roles().isEmpty());
    }
    @Test void movimientoNotificaAlActorYDirectiva() {
        var resultado=preparar("FINANZAS",TipoEventoAviso.MOVIMIENTO_REGISTRADO,movimiento());
        assertEquals(Set.of(actor),resultado.destinatariosDirectos()); assertEquals(Set.of(RolUsuario.DIRECTIVA),resultado.roles());
    }
    @Test void pagoNotificaAlSolicitanteYAlActorSinDestinatariosDuplicados() {
        var datos=movimiento(); datos.put("tipoMovimiento","INGRESO");datos.put("idReserva",UUID.randomUUID());datos.put("idSolicitante",actor);
        var resultado=preparar("FINANZAS",TipoEventoAviso.PAGO_REGISTRADO,datos);
        assertEquals(Set.of(actor),resultado.destinatariosDirectos()); assertTrue(resultado.roles().isEmpty());
    }
    @Test void rechazaEventosDeOtroOrigen() {
        var error=assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.RESERVA_SOLICITADA,reserva("PENDIENTE")));
        assertEquals(403,error.obtenerEstado().value());
    }
    @Test void rechazaDestinatariosSuministradosPorElEmisor() {
        var datos=reserva("PENDIENTE");datos.put("destinatarios",List.of(UUID.randomUUID()));
        assertEquals(400,assertThrows(FalloServicio.class,()->preparar("RESERVAS",TipoEventoAviso.RESERVA_SOLICITADA,datos)).obtenerEstado().value());
    }
    @Test void rechazaEstadoIncoherente() {
        assertThrows(FalloServicio.class,()->preparar("RESERVAS",TipoEventoAviso.RESERVA_APROBADA,reserva("PENDIENTE")));
    }
    @Test void pagoExigeReservaSolicitanteEIngreso() {
        assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.PAGO_REGISTRADO,movimiento()));
        var datos=movimiento();datos.put("idReserva",UUID.randomUUID());datos.put("idSolicitante",vecino);
        assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.PAGO_REGISTRADO,datos));
    }
    @Test void movimientoManualNoAdmiteReserva() {
        var datos=movimiento();datos.put("idReserva",UUID.randomUUID());
        assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.MOVIMIENTO_REGISTRADO,datos));
    }
    @Test void validaMontoYLongitudes() {
        var datos=movimiento();datos.put("montoEnPesos",0);
        assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.MOVIMIENTO_REGISTRADO,datos));
        datos.put("montoEnPesos",1000);datos.put("titulo","x".repeat(121));
        assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.MOVIMIENTO_REGISTRADO,datos));
    }
    @Test void aceptaTitulosUnicodeQueCumplenElLimiteDePostgres() {
        var datos=movimiento();datos.put("titulo","🟢".repeat(120));
        assertDoesNotThrow(()->preparar("FINANZAS",TipoEventoAviso.MOVIMIENTO_REGISTRADO,datos));
        datos.put("titulo","🟢".repeat(121));
        assertThrows(FalloServicio.class,()->preparar("FINANZAS",TipoEventoAviso.MOVIMIENTO_REGISTRADO,datos));
    }
}
