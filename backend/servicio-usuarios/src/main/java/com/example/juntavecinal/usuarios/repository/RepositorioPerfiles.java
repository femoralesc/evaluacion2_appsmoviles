package com.example.juntavecinal.usuarios.repository;

import com.example.juntavecinal.usuarios.model.Perfil;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface RepositorioPerfiles extends Repository<Perfil, UUID> {
    @Query("select p from Perfil p where p.nombreUsuario = :nombreUsuario")
    Optional<Perfil> buscarPorNombreUsuario(@Param("nombreUsuario") String nombreUsuario);
    @Query("select p from Perfil p where p.idUsuario = :idUsuario")
    Optional<Perfil> buscarPorIdUsuario(@Param("idUsuario") UUID idUsuario);
}
