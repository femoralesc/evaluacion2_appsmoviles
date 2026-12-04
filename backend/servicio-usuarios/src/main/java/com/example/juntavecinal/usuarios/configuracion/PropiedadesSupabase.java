package com.example.juntavecinal.usuarios.configuracion;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import java.net.URI;

@Validated
@ConfigurationProperties("supabase")
public record PropiedadesSupabase(@NotNull URI url, @NotBlank String clavePublicable) {
    @AssertTrue(message = "La URL de Supabase debe ser HTTPS y no incluir credenciales, ruta ni parámetros.")
    public boolean isUrlSegura() {
        return url != null && "https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null
            && url.getUserInfo() == null && url.getQuery() == null && url.getFragment() == null
            && (url.getPath().isEmpty() || url.getPath().equals("/"));
    }
    @Override public String toString() { return "PropiedadesSupabase[configuración omitida]"; }
}
