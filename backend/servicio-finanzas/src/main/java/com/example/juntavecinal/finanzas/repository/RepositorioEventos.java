package com.example.juntavecinal.finanzas.repository;
import com.example.juntavecinal.finanzas.model.MovimientoFinanciero;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
@Repository
public class RepositorioEventos {
    private final JdbcClient consultas;
    private final ObjectMapper conversor;
    public RepositorioEventos(JdbcClient consultas,ObjectMapper conversor) { this.consultas=consultas;this.conversor=conversor; }
    public void registrar(MovimientoFinanciero movimiento,UUID idSolicitante) {
        Map<String,Object> datos=new LinkedHashMap<>();
        datos.put("idMovimiento",movimiento.id().toString());
        datos.put("idActor",movimiento.idRegistrador().toString());
        datos.put("titulo",movimiento.titulo());
        datos.put("montoEnPesos",movimiento.montoEnPesos());
        datos.put("tipoMovimiento",movimiento.tipo().name());
        if(movimiento.idReserva()!=null) datos.put("idReserva",movimiento.idReserva().toString());
        if(idSolicitante!=null) datos.put("idSolicitante",idSolicitante.toString());
        String tipo=movimiento.idReserva()==null?"MOVIMIENTO_REGISTRADO":"PAGO_REGISTRADO";
        consultas.sql("insert into finanzas.eventos_pendientes(tipo,datos) values(:tipo,cast(:datos as jsonb))")
            .param("tipo",tipo).param("datos",conversor.writeValueAsString(datos)).update();
    }
}
