package com.example.juntavecinal.usuarios.model;

import java.util.UUID;

public record PerfilPublico(UUID idUsuario, String nombreUsuario, String nombre, RolUsuario rol) {}
