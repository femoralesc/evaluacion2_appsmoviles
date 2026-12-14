package com.example.juntavecinal.usuarios.repository;

import com.example.juntavecinal.usuarios.model.TokensSupabase;
import com.example.juntavecinal.usuarios.servicio.FalloServicio;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import java.util.Map;
import java.util.UUID;
import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.example.juntavecinal.usuarios.model.IdentidadRegistro;

@Repository
public class ClienteAutenticacionSupabase implements RepositorioAutenticacion {
    private final RestClient cliente;
    public ClienteAutenticacionSupabase(RestClient clienteAutenticacion) { this.cliente = clienteAutenticacion; }

    @Override public TokensSupabase solicitarAlta(String correo, String contrasena) {
        try {
            // La respuesta de signup puede ocultar identidades existentes: nunca se usa para crear un perfil.
            var alta = cliente.post().uri("/signup").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", correo, "password", contrasena)).retrieve().body(RespuestaAlta.class);
            if (alta == null || alta.tokenAcceso() == null || alta.tokenAcceso().isBlank()) return null;
            if (alta.tokenRenovacion() == null || alta.tokenRenovacion().isBlank() || alta.expiraEnSegundos() == null || alta.expiraEnSegundos() <= 0)
                throw FalloServicio.dependenciaNoDisponible();
            return new TokensSupabase(alta.tokenAcceso(), alta.tokenRenovacion(), alta.expiraEnSegundos());
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 429)
                throw new FalloServicio(HttpStatus.TOO_MANY_REQUESTS, "LIMITE_DE_INTENTOS", "Espera unos minutos antes de volver a solicitar el correo.");
            if (error.getStatusCode().value() == 400 || error.getStatusCode().value() == 422)
                throw new FalloServicio(HttpStatus.BAD_REQUEST, "REGISTRO_NO_DISPONIBLE", "No se pudo solicitar el registro. Revisa los datos y que el registro por correo esté habilitado.");
            throw FalloServicio.dependenciaNoDisponible();
        } catch (RestClientException error) { throw FalloServicio.dependenciaNoDisponible(); }
    }

    @Override public IdentidadRegistro obtenerIdentidadRegistro(String tokenAcceso) {
        try {
            var cuenta = cliente.get().uri("/user").header("Authorization", "Bearer " + tokenAcceso)
                .retrieve().body(CuentaRegistro.class);
            if (cuenta == null || cuenta.id() == null || cuenta.correo() == null) throw FalloServicio.dependenciaNoDisponible();
            return new IdentidadRegistro(cuenta.id(), cuenta.correo(), cuenta.correoConfirmadoEn() != null);
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 401 || error.getStatusCode().value() == 403) throw FalloServicio.accesoInvalido();
            throw FalloServicio.dependenciaNoDisponible();
        } catch (RestClientException error) { throw FalloServicio.dependenciaNoDisponible(); }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CuentaRegistro(UUID id, @JsonProperty("email") String correo,
        @JsonProperty("email_confirmed_at") Instant correoConfirmadoEn) {
        @Override public String toString() { return "CuentaRegistro[datos privados omitidos]"; }
    }
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RespuestaAlta(@JsonProperty("access_token") String tokenAcceso,
        @JsonProperty("refresh_token") String tokenRenovacion, @JsonProperty("expires_in") Long expiraEnSegundos) {
        @Override public String toString() { return "RespuestaAlta[tokens omitidos]"; }
    }

    @Override public TokensSupabase iniciarSesion(String correo, String contrasena) {
        return obtenerTokens("password", Map.of("email", correo, "password", contrasena));
    }
    @Override public TokensSupabase renovarSesion(String tokenRenovacion) {
        return obtenerTokens("refresh_token", Map.of("refresh_token", tokenRenovacion));
    }
    private TokensSupabase obtenerTokens(String tipo, Map<String, String> datos) {
        try {
            var tokens = cliente.post().uri("/token?grant_type=" + tipo)
                .contentType(MediaType.APPLICATION_JSON).body(datos).retrieve().body(TokensSupabase.class);
            if (tokens == null || tokens.tokenAcceso() == null || tokens.tokenAcceso().isBlank()
                || tokens.tokenRenovacion() == null || tokens.tokenRenovacion().isBlank() || tokens.expiraEnSegundos() <= 0) {
                throw FalloServicio.dependenciaNoDisponible();
            }
            return tokens;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 429) {
                throw new FalloServicio(HttpStatus.TOO_MANY_REQUESTS, "LIMITE_DE_INTENTOS", "Demasiados intentos. Espera antes de volver a intentar.");
            }
            if (error.getStatusCode().value() == 400 || error.getStatusCode().value() == 422) {
                throw new FalloServicio(HttpStatus.UNAUTHORIZED, "SESION_INVALIDA", "Los datos de acceso o de renovación no son válidos.");
            }
            throw FalloServicio.dependenciaNoDisponible();
        } catch (RestClientException error) {
            throw FalloServicio.dependenciaNoDisponible();
        }
    }
    @Override public void cerrarSesion(String tokenAcceso) {
        try {
            cliente.post().uri("/logout?scope=local").header("Authorization", "Bearer " + tokenAcceso)
                .retrieve().toBodilessEntity();
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 401 || error.getStatusCode().value() == 403) {
                throw new FalloServicio(HttpStatus.UNAUTHORIZED, "SESION_INVALIDA", "La sesión no es válida.");
            }
            throw FalloServicio.dependenciaNoDisponible();
        } catch (RestClientException error) {
            throw FalloServicio.dependenciaNoDisponible();
        }
    }
}
