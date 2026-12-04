package com.example.juntavecinal.reservas.repository;
import com.example.juntavecinal.reservas.model.AutorizacionUsuario;
import java.util.UUID;
public interface RepositorioUsuarios {
    AutorizacionUsuario obtenerAutorizacion(UUID idUsuario);
}
