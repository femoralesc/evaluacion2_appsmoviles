package com.example.juntavecinal.finanzas.model;
import java.time.*;
import java.util.UUID;
public record MovimientoVista(UUID id,String titulo,String categoria,long montoEnPesos,LocalDate fecha,
                              TipoMovimiento tipo,UUID idReserva,UUID idRegistrador,Instant creadoEn) {}
