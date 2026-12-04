package com.example.juntavecinal.finanzas.repository;
import com.example.juntavecinal.finanzas.model.AutorizacionUsuario;
import java.util.UUID;
public interface RepositorioUsuarios {
    AutorizacionUsuario obtenerAutorizacion(UUID idUsuario);
}
