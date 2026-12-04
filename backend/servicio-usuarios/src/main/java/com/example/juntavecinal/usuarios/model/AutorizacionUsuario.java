package com.example.juntavecinal.usuarios.model;

import java.util.UUID;

public record AutorizacionUsuario(UUID idUsuario, String nombre, RolUsuario rol, boolean activo) {}
