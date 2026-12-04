package com.example.juntavecinal.usuarios.servicio;

import com.example.juntavecinal.usuarios.model.*;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

@Component
public class PreparadorAvisos {
    private final ObjectMapper conversor;
    private final Validator validador;
    public PreparadorAvisos(ObjectMapper conversor, Validator validador) {
        this.conversor=conversor; this.validador=validador;
    }
    public PreparacionAviso preparar(String origen, SolicitudEvento evento) {
        if(evento==null || !validador.validate(evento).isEmpty() || !evento.datos().isObject()) throw datosInvalidos();
        if(!evento.tipoEvento().obtenerOrigen().equals(origen)) {
            throw new FalloServicio(HttpStatus.FORBIDDEN,"ORIGEN_NO_PERMITIDO","El servicio no puede enviar este tipo de evento.");
        }
        try {
            return origen.equals("RESERVAS") ? prepararReserva(evento) : prepararFinanzas(evento);
        } catch(JacksonException | IllegalArgumentException error) { throw datosInvalidos(); }
    }
    private PreparacionAviso prepararReserva(SolicitudEvento evento) {
        exigirCampos(evento,Set.of("idReserva","idSolicitante","idActor","nombreSolicitante","fecha","hora","motivo","estado"));
        var datos=conversor.treeToValue(evento.datos(),DatosEventoReserva.class);
        if(!validador.validate(datos).isEmpty()) throw datosInvalidos();
        var tipo=evento.tipoEvento();
        String estado=switch(tipo) {
            case RESERVA_SOLICITADA, RESERVA_EDITADA -> "PENDIENTE";
            case RESERVA_CANCELADA -> "CANCELADA";
            case RESERVA_APROBADA -> "APROBADA";
            case RESERVA_RECHAZADA -> "RECHAZADA";
            default -> throw datosInvalidos();
        };
        if(!estado.equals(datos.estado())) throw datosInvalidos();
        Set<UUID> directos=new HashSet<>(); directos.add(datos.idSolicitante());
        Set<RolUsuario> roles=new HashSet<>();
        switch(tipo) {
            case RESERVA_SOLICITADA, RESERVA_EDITADA, RESERVA_CANCELADA -> roles.add(RolUsuario.DIRECTIVA);
            case RESERVA_APROBADA -> { directos.add(datos.idActor()); roles.add(RolUsuario.TESORERIA); }
            case RESERVA_RECHAZADA -> directos.add(datos.idActor());
            default -> throw datosInvalidos();
        }
        String accion=switch(tipo) {
            case RESERVA_SOLICITADA -> "solicitada"; case RESERVA_EDITADA -> "editada";
            case RESERVA_CANCELADA -> "cancelada"; case RESERVA_APROBADA -> "aprobada";
            case RESERVA_RECHAZADA -> "rechazada"; default -> throw datosInvalidos();
        };
        return new PreparacionAviso(directos,roles,"Reserva "+accion,
            "Reserva "+accion+" para el "+datos.fecha()+" a las "+datos.hora()+". Motivo: "+datos.motivo());
    }
    private PreparacionAviso prepararFinanzas(SolicitudEvento evento) {
        exigirCampos(evento,Set.of("idMovimiento","idActor","titulo","montoEnPesos","tipoMovimiento","idReserva","idSolicitante"));
        var datos=conversor.treeToValue(evento.datos(),DatosEventoFinanzas.class);
        if(!validador.validate(datos).isEmpty() || datos.titulo().codePointCount(0,datos.titulo().length())>120
            || !Set.of("INGRESO","GASTO").contains(datos.tipoMovimiento())) throw datosInvalidos();
        Set<UUID> directos=new HashSet<>(); directos.add(datos.idActor());
        if(evento.tipoEvento()==TipoEventoAviso.PAGO_REGISTRADO) {
            if(datos.idReserva()==null || datos.idSolicitante()==null || !datos.tipoMovimiento().equals("INGRESO")) throw datosInvalidos();
            directos.add(datos.idSolicitante());
            return new PreparacionAviso(directos,Set.of(),"Pago registrado",
                "Se registró un pago de "+datos.montoEnPesos()+" pesos. "+datos.titulo());
        }
        if(datos.idReserva()!=null || datos.idSolicitante()!=null) throw datosInvalidos();
        return new PreparacionAviso(directos,Set.of(RolUsuario.DIRECTIVA),"Movimiento registrado",
            "Se registró "+(datos.tipoMovimiento().equals("INGRESO")?"un ingreso":"un gasto")+" de "+datos.montoEnPesos()+" pesos. "+datos.titulo());
    }
    private void exigirCampos(SolicitudEvento evento,Set<String> permitidos) {
        for(String campo:evento.datos().propertyNames()) if(!permitidos.contains(campo)) throw datosInvalidos();
    }
    private FalloServicio datosInvalidos() {
        return new FalloServicio(HttpStatus.BAD_REQUEST,"EVENTO_INVALIDO","Los datos del evento no son válidos.");
    }
}
