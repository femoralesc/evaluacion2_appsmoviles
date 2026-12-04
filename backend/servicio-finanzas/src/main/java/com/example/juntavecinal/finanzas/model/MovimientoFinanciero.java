package com.example.juntavecinal.finanzas.model;
import java.time.*;
import java.util.UUID;
public record MovimientoFinanciero(UUID id,String titulo,String categoria,long montoEnPesos,LocalDate fecha,
    TipoMovimiento tipo,UUID idReserva,UUID idRegistrador,UUID claveIdempotencia,String huellaSolicitud,Instant creadoEn) {
    public MovimientoVista obtenerVista() {
        return new MovimientoVista(id,titulo,categoria,montoEnPesos,fecha,tipo,idReserva,idRegistrador,creadoEn);
    }
}
