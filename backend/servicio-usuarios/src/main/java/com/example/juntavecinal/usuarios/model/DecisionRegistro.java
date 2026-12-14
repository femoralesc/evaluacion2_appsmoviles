package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.*;

public record DecisionRegistro(
    @NotNull EstadoRegistro estado,
    @NotNull @PositiveOrZero Long version,
    @Size(max = 300) String motivo
) {}
