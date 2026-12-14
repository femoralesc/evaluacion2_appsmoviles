package com.example.juntavecinal.usuarios.servicio;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.RepositorioPerfiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class ServicioRegistroPerfiles {
    private final RepositorioPerfiles perfiles;
    public ServicioRegistroPerfiles(RepositorioPerfiles perfiles) { this.perfiles = perfiles; }

    @Transactional
    public Perfil completar(UUID idUsuario, SolicitudRegistro solicitud) {
        var existente = perfiles.buscarPorIdUsuario(idUsuario);
        // Repetir el registro nunca cambia nombre, rol, estado ni una decisión anterior.
        if (existente.isPresent()) return existente.get();
        if (perfiles.buscarPorNombreUsuario(solicitud.nombreUsuario()).isPresent())
            throw new FalloServicio(HttpStatus.CONFLICT, "USUARIO_NO_DISPONIBLE", "Ese nombre de usuario no está disponible. Elige otro y completa la solicitud.");
        if (perfiles.buscarPorCorreo(solicitud.correo()).isPresent())
            throw new FalloServicio(HttpStatus.CONFLICT, "REGISTRO_NO_DISPONIBLE", "No se pudo completar el registro. Contacta con Directiva.");
        return perfiles.saveAndFlush(Perfil.vecinoPendiente(idUsuario, solicitud));
    }

    @Transactional
    public RegistroVecino decidir(UUID responsable, UUID idUsuario, DecisionRegistro decision) {
        // El rol se consulta dentro de la transacción y nunca procede de metadatos editables de Auth.
        var directiva = perfiles.buscarPorIdUsuario(responsable).orElseThrow(FalloServicio::accesoInvalido);
        if (!directiva.estaActivo() || directiva.obtenerPerfilPublico().rol() != RolUsuario.DIRECTIVA)
            throw new FalloServicio(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "Solo Directiva puede revisar cuentas de vecinos.");
        var perfil = perfiles.buscarPorIdUsuario(idUsuario).orElseThrow(() ->
            new FalloServicio(HttpStatus.NOT_FOUND, "REGISTRO_NO_ENCONTRADO", "No se encontró la solicitud."));
        if (perfil.obtenerEstadoRegistro() != EstadoRegistro.PENDIENTE || perfil.obtenerVersion() != decision.version())
            throw new FalloServicio(HttpStatus.CONFLICT, "REGISTRO_MODIFICADO", "La solicitud cambió o ya fue revisada. Actualiza la lista.");
        var motivo = decision.motivo() == null ? "" : decision.motivo().trim();
        if (decision.estado() == EstadoRegistro.PENDIENTE || (decision.estado() == EstadoRegistro.RECHAZADA && motivo.isBlank()))
            throw new FalloServicio(HttpStatus.BAD_REQUEST, "DECISION_INVALIDA", "Para rechazar debes indicar un motivo.");
        perfil.decidirRegistro(decision.estado(), motivo, responsable);
        return perfiles.saveAndFlush(perfil).obtenerRegistro();
    }
}
