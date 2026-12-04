package com.example.juntavecinal.finanzas.repository;
import com.example.juntavecinal.finanzas.model.EventoPendiente;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

@Repository
public class RepositorioEntregas {
    private final JdbcClient consultas;
    private final ObjectMapper conversor;
    public RepositorioEntregas(JdbcClient consultas,ObjectMapper conversor) { this.consultas=consultas;this.conversor=conversor; }
    public Optional<EventoPendiente> bloquearSiguiente(int maxIntentos) {
        return consultas.sql("select id_evento,tipo,datos::text,intentos from finanzas.eventos_pendientes "
            +"where entregado_en is null and proximo_intento_en<=now() and intentos<:maximo "
            +"order by proximo_intento_en,id_evento limit 1 for update skip locked")
            .param("maximo",maxIntentos).query((fila,numero)->new EventoPendiente(fila.getObject("id_evento",UUID.class),
                fila.getString("tipo"),conversor.readTree(fila.getString("datos")),fila.getInt("intentos"))).optional();
    }
    public void confirmar(UUID evento) {
        consultas.sql("update finanzas.eventos_pendientes set intentos=intentos+1,entregado_en=clock_timestamp() where id_evento=:id")
            .param("id",evento).update();
    }
    public void posponer(UUID evento,long segundos) {
        consultas.sql("update finanzas.eventos_pendientes set intentos=intentos+1,"
            +"proximo_intento_en=clock_timestamp()+(:segundos * interval '1 second') where id_evento=:id")
            .param("segundos",segundos).param("id",evento).update();
    }
}
