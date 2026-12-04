package com.example.juntavecinal.finanzas.model;
import jakarta.validation.constraints.*;
public record SolicitudPago(@NotNull(message="Ingresa el monto.") @Positive(message="El monto debe ser mayor que cero.") Long montoEnPesos) {}
