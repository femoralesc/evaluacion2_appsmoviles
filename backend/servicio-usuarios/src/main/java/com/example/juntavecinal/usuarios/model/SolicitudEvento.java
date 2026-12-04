package com.example.juntavecinal.usuarios.model;

import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;
import java.util.UUID;

public record SolicitudEvento(@NotNull UUID idEvento, @NotNull TipoEventoAviso tipoEvento, @NotNull JsonNode datos) {}
