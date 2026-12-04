package com.example.juntavecinal.usuarios.model;

public record SesionIniciada(String tokenAcceso, String tokenRenovacion, long expiraEnSegundos, PerfilPublico perfil) {
    @Override public String toString() { return "SesionIniciada[tokens omitidos]"; }
}
