package com.example.juntavecinal.reservas.model;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
public record EventoPendiente(UUID idEvento, String tipo, JsonNode datos, int intentos) {}
