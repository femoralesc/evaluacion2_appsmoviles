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

@Repository
public class ClienteAutenticacionSupabase implements RepositorioAutenticacion {
    private final RestClient cliente;
    public ClienteAutenticacionSupabase(RestClient clienteAutenticacion) { this.cliente = clienteAutenticacion; }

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
