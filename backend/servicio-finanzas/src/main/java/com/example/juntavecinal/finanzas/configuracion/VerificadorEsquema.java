package com.example.juntavecinal.finanzas.configuracion;
import org.springframework.boot.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
@Component
public class VerificadorEsquema implements ApplicationRunner {
    private final JdbcClient consultas;
    public VerificadorEsquema(JdbcClient consultas) { this.consultas=consultas; }
    @Override public void run(ApplicationArguments argumentos) {
        var acceso=consultas.sql("select has_schema_privilege(current_user,'finanzas','USAGE') as finanzas,"
            +"has_schema_privilege(current_user,'usuarios','USAGE') as usuarios,"
            +"has_schema_privilege(current_user,'reservas','USAGE') as reservas").query().singleRow();
        if(!Boolean.TRUE.equals(acceso.get("finanzas")) || Boolean.TRUE.equals(acceso.get("usuarios")) || Boolean.TRUE.equals(acceso.get("reservas"))) {
            throw new IllegalStateException("Finanzas requiere una identidad restringida a su propio esquema.");
        }
        consultas.sql("select id from finanzas.movimientos where false").query(java.util.UUID.class).list();
        consultas.sql("select id_evento from finanzas.eventos_pendientes where false").query(java.util.UUID.class).list();
    }
}
