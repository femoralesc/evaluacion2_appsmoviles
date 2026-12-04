package com.example.juntavecinal.finanzas.model;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.*;
import java.util.UUID;
@JsonIgnoreProperties(ignoreUnknown=true)
public record ReservaRemota(UUID id,UUID idSolicitante,String motivo,LocalDate fecha,LocalTime hora,EstadoReserva estado) {}
