package com.example.juntavecinal.finanzas.model;
import jakarta.validation.constraints.*;
public record SolicitudMovimiento(
    @NotBlank(message="Ingresa una descripción.") @Size(max=120,message="La descripción admite hasta 120 caracteres.") String titulo,
    @NotBlank(message="Ingresa una categoría.") @Size(max=80,message="La categoría admite hasta 80 caracteres.") String categoria,
    @NotNull(message="Ingresa el monto.") @Positive(message="El monto debe ser mayor que cero.") Long montoEnPesos,
    @NotNull(message="Selecciona ingreso o gasto.") TipoMovimiento tipo) {}
