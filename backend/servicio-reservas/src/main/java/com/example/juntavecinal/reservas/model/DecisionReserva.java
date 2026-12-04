package com.example.juntavecinal.reservas.model;
import jakarta.validation.constraints.*;
public record DecisionReserva(
    @NotNull(message = "Selecciona un estado.") EstadoReserva estado,
    @NotNull(message = "Falta la versión.") @PositiveOrZero(message = "La versión no es válida.") Long version) {}
