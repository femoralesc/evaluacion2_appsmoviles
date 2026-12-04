package com.example.juntavecinal.finanzas.repository;
import com.example.juntavecinal.finanzas.model.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.sql.Types;
import java.time.*;
import java.util.*;
@Repository
public class RepositorioMovimientos {
    private static final String COLUMNAS="id,titulo,categoria,monto_en_pesos,fecha,tipo,id_reserva,id_registrador,clave_idempotencia,huella_solicitud,creado_en";
    private final JdbcClient consultas;
    private final RowMapper<MovimientoFinanciero> mapeador=(fila,numero)->new MovimientoFinanciero(
        fila.getObject("id",UUID.class),fila.getString("titulo"),fila.getString("categoria"),fila.getLong("monto_en_pesos"),
        fila.getObject("fecha",LocalDate.class),TipoMovimiento.valueOf(fila.getString("tipo")),fila.getObject("id_reserva",UUID.class),
        fila.getObject("id_registrador",UUID.class),fila.getObject("clave_idempotencia",UUID.class),fila.getString("huella_solicitud"),
        fila.getTimestamp("creado_en").toInstant());
    public RepositorioMovimientos(JdbcClient consultas) { this.consultas=consultas; }
    public Optional<MovimientoFinanciero> buscarPorClave(UUID idRegistrador,UUID clave) {
        return consultas.sql("select "+COLUMNAS+" from finanzas.movimientos where id_registrador=:actor and clave_idempotencia=:clave")
            .param("actor",idRegistrador).param("clave",clave).query(mapeador).optional();
    }
    public Optional<MovimientoFinanciero> insertarSiAusente(DatosRegistro datos) {
        // Solo se resuelve el conflicto de la clave del registrador. El doble pago
        // con otra clave debe fallar por el índice único de id_reserva.
        return consultas.sql("insert into finanzas.movimientos(titulo,categoria,monto_en_pesos,fecha,tipo,id_reserva,id_registrador,clave_idempotencia,huella_solicitud) "
            +"values(:titulo,:categoria,:monto,:fecha,:tipo,:reserva,:actor,:clave,:huella) "
            +"on conflict(id_registrador,clave_idempotencia) do nothing returning "+COLUMNAS)
            .param("titulo",datos.titulo()).param("categoria",datos.categoria()).param("monto",datos.montoEnPesos())
            .param("fecha",datos.fecha()).param("tipo",datos.tipo().name()).param("reserva",datos.idReserva(),Types.OTHER)
            .param("actor",datos.idRegistrador()).param("clave",datos.claveIdempotencia()).param("huella",datos.huellaSolicitud()).query(mapeador).optional();
    }
    public boolean existePago(UUID idReserva) {
        return consultas.sql("select exists(select 1 from finanzas.movimientos where id_reserva=:reserva)")
            .param("reserva",idReserva).query(Boolean.class).single();
    }
    public long contarMes(YearMonth mes) {
        return consultas.sql("select count(*) from finanzas.movimientos where fecha>=:desde and fecha<:hasta")
            .param("desde",mes.atDay(1)).param("hasta",mes.plusMonths(1).atDay(1)).query(Long.class).single();
    }
    public List<MovimientoFinanciero> listarMes(YearMonth mes,int pagina,int tamano) {
        return consultas.sql("select "+COLUMNAS+" from finanzas.movimientos where fecha>=:desde and fecha<:hasta "
            +"order by creado_en desc,id desc limit :tamano offset :inicio")
            .param("desde",mes.atDay(1)).param("hasta",mes.plusMonths(1).atDay(1)).param("tamano",tamano)
            .param("inicio",(long)pagina*tamano).query(mapeador).list();
    }
    public TotalesFinancieros sumarMes(YearMonth mes) {
        return consultas.sql("select coalesce(sum(monto_en_pesos) filter(where tipo='INGRESO'),0) as ingresos,"
            +"coalesce(sum(monto_en_pesos) filter(where tipo='GASTO'),0) as gastos "
            +"from finanzas.movimientos where fecha>=:desde and fecha<:hasta")
            .param("desde",mes.atDay(1)).param("hasta",mes.plusMonths(1).atDay(1))
            .query((fila,numero)->new TotalesFinancieros(fila.getBigDecimal("ingresos").toBigIntegerExact(),fila.getBigDecimal("gastos").toBigIntegerExact())).single();
    }
    public List<TotalCategoria> agruparMes(YearMonth mes) {
        return consultas.sql("select tipo,categoria,sum(monto_en_pesos) as total from finanzas.movimientos "
            +"where fecha>=:desde and fecha<:hasta group by tipo,categoria order by tipo,categoria")
            .param("desde",mes.atDay(1)).param("hasta",mes.plusMonths(1).atDay(1))
            .query((fila,numero)->new TotalCategoria(TipoMovimiento.valueOf(fila.getString("tipo")),fila.getString("categoria"),
                fila.getBigDecimal("total").toBigIntegerExact())).list();
    }
}
