package com.example.juntavecinal.usuarios.model;
import java.time.Instant;
import java.util.UUID;
public record AvisoVista(UUID id, String titulo, String mensaje, Instant creadoEn, Instant leidoEn) {}
