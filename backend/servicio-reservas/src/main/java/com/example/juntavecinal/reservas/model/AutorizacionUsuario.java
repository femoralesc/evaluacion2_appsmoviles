package com.example.juntavecinal.reservas.model;

import java.util.UUID;

public record AutorizacionUsuario(UUID idUsuario, String nombre, RolUsuario rol, boolean activo) {}

