package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.UUID;

public record DatosEventoReserva(@NotNull UUID idReserva, @NotNull UUID idSolicitante,
    @NotNull UUID idActor, @NotBlank @Size(max=120) String nombreSolicitante,
    @NotNull LocalDate fecha, @NotNull LocalTime hora, @NotBlank @Size(max=300) String motivo,
    @NotBlank String estado) {}
