package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.*;
import java.util.Locale;

public record SolicitudRegistro(
    @NotBlank @Size(max = 120) String nombre,
    @NotBlank @Pattern(regexp = "^[a-zA-Z0-9][a-zA-Z0-9._-]{2,49}$", message = "Usa entre 3 y 50 letras sin tildes, números, puntos, guiones o guion bajo.") String nombreUsuario,
    @NotBlank @Email @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") @Size(max = 254) String correo,
    @NotBlank @Size(min = 12, max = 128, message = "Usa una contraseña de 12 a 128 caracteres.") String contrasena
) {
    public SolicitudRegistro {
        nombre = nombre == null ? null : nombre.trim();
        nombreUsuario = nombreUsuario == null ? null : nombreUsuario.trim().toLowerCase(Locale.ROOT);
        correo = correo == null ? null : correo.trim().toLowerCase(Locale.ROOT);
    }
    @Override public String toString() { return "SolicitudRegistro[datos privados omitidos]"; }
}
