package com.example.juntavecinal.reservas.model;
import jakarta.validation.constraints.*;
public record VersionReserva(@NotNull(message = "Falta la versión.") @PositiveOrZero(message = "La versión no es válida.") Long version) {}
