package com.example.juntavecinal.usuarios.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TokensSupabase(
    @JsonProperty("access_token") String tokenAcceso,
    @JsonProperty("refresh_token") String tokenRenovacion,
    @JsonProperty("expires_in") long expiraEnSegundos
) {
    @Override public String toString() { return "TokensSupabase[tokens omitidos]"; }
}
