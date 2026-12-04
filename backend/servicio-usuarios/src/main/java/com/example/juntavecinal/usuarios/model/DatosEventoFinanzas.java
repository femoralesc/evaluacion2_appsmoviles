package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record DatosEventoFinanzas(@NotNull UUID idMovimiento, @NotNull UUID idActor,
    @NotBlank String titulo, @NotNull @Positive Long montoEnPesos,
    @NotBlank String tipoMovimiento, UUID idReserva, UUID idSolicitante) {}
