package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitudRenovacion(
    @NotBlank(message = "Falta el token de renovación.") @Size(max = 8192, message = "El token es demasiado largo.") String tokenRenovacion
) {
    @Override public String toString() { return "SolicitudRenovacion[token omitido]"; }
}
