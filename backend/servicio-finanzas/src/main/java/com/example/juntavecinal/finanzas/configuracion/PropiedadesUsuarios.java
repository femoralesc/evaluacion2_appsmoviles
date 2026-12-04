package com.example.juntavecinal.finanzas.configuracion;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import java.net.URI;
@Validated
@ConfigurationProperties("usuarios")
public record PropiedadesUsuarios(@NotNull URI url, @NotBlank @Size(min = 32) String claveServicio) {
    @AssertTrue(message = "Usuarios debe utilizar HTTPS o HTTP local durante el desarrollo.")
    public boolean isUrlSegura() {
        return url != null && url.getHost() != null && url.getUserInfo() == null && url.getQuery() == null && url.getFragment() == null
            && (url.getPath().isEmpty() || url.getPath().equals("/"))
            && ("https".equalsIgnoreCase(url.getScheme()) || ("http".equalsIgnoreCase(url.getScheme())
                && (url.getHost().equals("localhost") || url.getHost().equals("127.0.0.1"))));
    }
    @Override public String toString() { return "PropiedadesUsuarios[clave omitida]"; }
}
