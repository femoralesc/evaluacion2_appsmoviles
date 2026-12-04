package com.example.juntavecinal.reservas.model;
import jakarta.validation.constraints.*;
import java.time.*;
public record EdicionReserva(
    @NotNull(message = "Selecciona una fecha.") LocalDate fecha,
    @NotNull(message = "Selecciona un horario.") @com.fasterxml.jackson.annotation.JsonFormat(pattern = "HH:mm") LocalTime hora,
    @NotBlank(message = "Ingresa el motivo.") @Size(max = 300, message = "El motivo admite hasta 300 caracteres.") String motivo,
    @NotNull(message = "Falta la versión.") @PositiveOrZero(message = "La versión no es válida.") Long version) {}
