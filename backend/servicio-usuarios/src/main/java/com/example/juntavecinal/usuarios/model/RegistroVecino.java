package com.example.juntavecinal.usuarios.model;

import java.time.Instant;
import java.util.UUID;

public record RegistroVecino(UUID idUsuario, String nombreUsuario, String nombre, String correo,
    EstadoRegistro estado, Instant creadoEn, long version) {}
