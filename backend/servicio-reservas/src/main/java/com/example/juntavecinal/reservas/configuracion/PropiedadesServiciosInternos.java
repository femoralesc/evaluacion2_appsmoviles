package com.example.juntavecinal.reservas.configuracion;
import org.springframework.boot.context.properties.ConfigurationProperties;
@ConfigurationProperties("servicios.internos")
public record PropiedadesServiciosInternos(String claveFinanzas) {
    @Override public String toString() { return "PropiedadesServiciosInternos[clave omitida]"; }
}
