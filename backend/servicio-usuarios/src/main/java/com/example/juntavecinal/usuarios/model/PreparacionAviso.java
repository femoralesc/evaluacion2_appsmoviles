package com.example.juntavecinal.usuarios.model;
import java.util.Set;
import java.util.UUID;
public record PreparacionAviso(Set<UUID> destinatariosDirectos, Set<RolUsuario> roles, String titulo, String mensaje) {}
