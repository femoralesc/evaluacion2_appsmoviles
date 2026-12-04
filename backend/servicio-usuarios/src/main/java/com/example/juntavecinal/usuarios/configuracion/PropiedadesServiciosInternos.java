package com.example.juntavecinal.usuarios.configuracion;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("servicios.internos")
public record PropiedadesServiciosInternos(String claveReservas, String claveFinanzas) {
    @Override public String toString() { return "PropiedadesServiciosInternos[claves omitidas]"; }
}
