package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitudAcceso(
    @NotBlank(message = "Ingresa tu usuario.") @Size(max = 50, message = "El usuario admite hasta 50 caracteres.") String nombreUsuario,
    @NotBlank(message = "Ingresa tu contraseña.") @Size(max = 256, message = "La contraseña es demasiado larga.") String contrasena
) {
    @Override public String toString() { return "SolicitudAcceso[credenciales omitidas]"; }
}
