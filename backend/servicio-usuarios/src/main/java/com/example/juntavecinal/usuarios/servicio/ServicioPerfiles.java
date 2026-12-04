package com.example.juntavecinal.usuarios.servicio;

import com.example.juntavecinal.usuarios.model.Perfil;
import com.example.juntavecinal.usuarios.repository.RepositorioPerfiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class ServicioPerfiles {
    private final RepositorioPerfiles repositorio;
    public ServicioPerfiles(RepositorioPerfiles repositorio) { this.repositorio = repositorio; }
    public Perfil obtenerPerfil(UUID idUsuario) {
        return repositorio.buscarPorIdUsuario(idUsuario).orElseThrow(
            () -> new FalloServicio(HttpStatus.NOT_FOUND, "PERFIL_NO_ENCONTRADO", "No se encontró el perfil."));
    }
    public Perfil obtenerPerfilActivo(UUID idUsuario) {
        var perfil = obtenerPerfil(idUsuario);
        if (!perfil.estaActivo()) throw new FalloServicio(HttpStatus.FORBIDDEN, "PERFIL_INACTIVO", "Tu perfil no está habilitado.");
        return perfil;
    }
}
