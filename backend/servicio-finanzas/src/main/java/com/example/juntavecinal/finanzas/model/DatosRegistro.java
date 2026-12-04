package com.example.juntavecinal.finanzas.model;
import java.time.LocalDate;
import java.util.UUID;
public record DatosRegistro(String titulo,String categoria,long montoEnPesos,LocalDate fecha,TipoMovimiento tipo,
                            UUID idReserva,UUID idRegistrador,UUID claveIdempotencia,String huellaSolicitud,UUID idSolicitante) {}
