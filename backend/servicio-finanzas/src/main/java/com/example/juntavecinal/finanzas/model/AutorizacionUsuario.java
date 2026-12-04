package com.example.juntavecinal.finanzas.model;

import java.util.UUID;

public record AutorizacionUsuario(UUID idUsuario, String nombre, RolUsuario rol, boolean activo) {}
