package com.example.juntavecinal.reservas.model;
import java.time.*;
import java.util.UUID;
public record ReservaVista(UUID id, UUID idSolicitante, String nombreSolicitante, LocalDate fecha,
                           @com.fasterxml.jackson.annotation.JsonFormat(pattern = "HH:mm") LocalTime hora, String motivo, EstadoReserva estado, Instant creadaEn, long version) {}
