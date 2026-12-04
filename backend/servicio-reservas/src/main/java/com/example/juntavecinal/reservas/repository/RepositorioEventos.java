package com.example.juntavecinal.reservas.repository;
import com.example.juntavecinal.reservas.model.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

@Repository
public class RepositorioEventos {
    private final JdbcClient consultas;
    private final ObjectMapper conversor;
    public RepositorioEventos(JdbcClient consultas, ObjectMapper conversor) { this.consultas = consultas; this.conversor = conversor; }
    public void registrar(TipoEventoReserva tipo, ReservaVista reserva, UUID idActor) {
        var datos = Map.of("idReserva", reserva.id().toString(), "idSolicitante", reserva.idSolicitante().toString(),
            "idActor", idActor.toString(), "nombreSolicitante", reserva.nombreSolicitante(), "fecha", reserva.fecha().toString(),
            "hora", reserva.hora().toString(), "motivo", reserva.motivo(), "estado", reserva.estado().name());
        // JdbcClient comparte la conexión y transacción de JPA mediante el mismo DataSource.
        consultas.sql("insert into reservas.eventos_pendientes(tipo, datos) values (:tipo, cast(:datos as jsonb))")
            .param("tipo", tipo.name()).param("datos", conversor.writeValueAsString(datos)).update();
    }
}
