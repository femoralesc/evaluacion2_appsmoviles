package com.example.juntavecinal.finanzas.model;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
public record EventoPendiente(UUID idEvento, String tipo, JsonNode datos, int intentos) {}
