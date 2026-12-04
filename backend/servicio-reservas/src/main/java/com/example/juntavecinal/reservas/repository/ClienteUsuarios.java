package com.example.juntavecinal.reservas.repository;
import com.example.juntavecinal.reservas.model.AutorizacionUsuario;
import com.example.juntavecinal.reservas.servicio.FalloServicio;
import org.springframework.stereotype.Repository;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.*;
import java.util.UUID;

@Repository
public class ClienteUsuarios implements RepositorioUsuarios {
    private final RestClient cliente;
    public ClienteUsuarios(RestClient transporteUsuarios) { this.cliente = transporteUsuarios; }
    @Override public AutorizacionUsuario obtenerAutorizacion(UUID idUsuario) {
        try {
            var autorizacion = cliente.get().uri("/interno/v1/usuarios/{id}/autorizacion", idUsuario)
                .retrieve().body(AutorizacionUsuario.class);
            if (autorizacion == null || !idUsuario.equals(autorizacion.idUsuario()) || autorizacion.rol() == null
                || autorizacion.nombre() == null || autorizacion.nombre().isBlank()) {
                throw FalloServicio.dependenciaNoDisponible();
            }
            if (!autorizacion.activo()) throw new FalloServicio(HttpStatus.FORBIDDEN, "PERFIL_INACTIVO", "Tu perfil no está habilitado.");
            return autorizacion;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                throw new FalloServicio(HttpStatus.FORBIDDEN, "PERFIL_NO_HABILITADO", "No tienes un perfil habilitado.");
            }
            throw FalloServicio.dependenciaNoDisponible();
        } catch (RestClientException error) {
            throw FalloServicio.dependenciaNoDisponible();
        }
    }
}
