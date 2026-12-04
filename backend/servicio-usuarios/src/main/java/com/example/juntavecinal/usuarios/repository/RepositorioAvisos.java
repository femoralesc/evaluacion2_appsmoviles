package com.example.juntavecinal.usuarios.repository;

import com.example.juntavecinal.usuarios.model.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public class RepositorioAvisos {
    private final JdbcClient consultas;
    private final RowMapper<AvisoVista> mapeador=(fila,numero)->new AvisoVista(fila.getObject("id",UUID.class),
        fila.getString("titulo"),fila.getString("mensaje"),fila.getTimestamp("creado_en").toInstant(),
        fila.getTimestamp("leido_en")==null?null:fila.getTimestamp("leido_en").toInstant());
    public RepositorioAvisos(JdbcClient consultas) { this.consultas=consultas; }
    public boolean registrarEvento(String origen,SolicitudEvento evento,String datos) {
        return consultas.sql("insert into usuarios.eventos_recibidos(origen,id_evento,tipo_evento,datos) "
            +"values(:origen,:id,:tipo,cast(:datos as jsonb)) on conflict(origen,id_evento) do nothing returning id_evento")
            .param("origen",origen).param("id",evento.idEvento()).param("tipo",evento.tipoEvento().name()).param("datos",datos)
            .query(UUID.class).optional().isPresent();
    }
    public boolean coincideEvento(String origen,SolicitudEvento evento,String datos) {
        return consultas.sql("select exists(select 1 from usuarios.eventos_recibidos where origen=:origen and id_evento=:id "
            +"and tipo_evento=:tipo and datos=cast(:datos as jsonb))")
            .param("origen",origen).param("id",evento.idEvento()).param("tipo",evento.tipoEvento().name()).param("datos",datos)
            .query(Boolean.class).single();
    }
    public List<UUID> resolverDestinatarios(PreparacionAviso preparacion) {
        var roles=preparacion.roles().isEmpty()?List.of("SIN_ROL"):preparacion.roles().stream().map(Enum::name).toList();
        return consultas.sql("select id_usuario from usuarios.perfiles where activo and (id_usuario in (:directos) or rol in (:roles)) order by id_usuario")
            .param("directos",preparacion.destinatariosDirectos()).param("roles",roles).query(UUID.class).list();
    }
    public void guardarAviso(String origen,UUID idEvento,UUID destinatario,PreparacionAviso preparacion) {
        consultas.sql("insert into usuarios.avisos(origen,id_evento,id_destinatario,titulo,mensaje) values(:origen,:evento,:destinatario,:titulo,:mensaje)")
            .param("origen",origen).param("evento",idEvento).param("destinatario",destinatario)
            .param("titulo",preparacion.titulo()).param("mensaje",preparacion.mensaje()).update();
    }
    public long contar(UUID usuario,boolean soloNoLeidos) {
        return consultas.sql("select count(*) from usuarios.avisos where id_destinatario=:usuario"+(soloNoLeidos?" and leido_en is null":""))
            .param("usuario",usuario).query(Long.class).single();
    }
    public List<AvisoVista> listar(UUID usuario,int pagina,int tamano,boolean soloNoLeidos) {
        return consultas.sql("select id,titulo,mensaje,creado_en,leido_en from usuarios.avisos where id_destinatario=:usuario"
            +(soloNoLeidos?" and leido_en is null":"")+" order by creado_en desc,id desc limit :tamano offset :inicio")
            .param("usuario",usuario).param("tamano",tamano).param("inicio",(long)pagina*tamano).query(mapeador).list();
    }
    public Optional<AvisoVista> marcarLeido(UUID usuario,UUID aviso) {
        return consultas.sql("update usuarios.avisos set leido_en=coalesce(leido_en,greatest(now(),creado_en)) "
            +"where id=:aviso and id_destinatario=:usuario returning id,titulo,mensaje,creado_en,leido_en")
            .param("usuario",usuario).param("aviso",aviso).query(mapeador).optional();
    }
    public int marcarTodos(UUID usuario) {
        return consultas.sql("update usuarios.avisos set leido_en=greatest(now(),creado_en) where id_destinatario=:usuario and leido_en is null")
            .param("usuario",usuario).update();
    }
}
