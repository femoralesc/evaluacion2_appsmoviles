package com.example.juntavecinal.usuarios.model;

import java.util.UUID;

public record IdentidadRegistro(UUID idUsuario, String correo, boolean correoConfirmado) {
    @Override public String toString() { return "IdentidadRegistro[datos privados omitidos]"; }
}
