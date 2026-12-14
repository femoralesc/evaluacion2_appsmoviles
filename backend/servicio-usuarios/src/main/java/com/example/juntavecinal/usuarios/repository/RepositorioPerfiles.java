package com.example.juntavecinal.usuarios.repository;

import com.example.juntavecinal.usuarios.model.Perfil;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Pageable;

public interface RepositorioPerfiles extends Repository<Perfil, UUID> {
    @Query("select p from Perfil p where p.nombreUsuario = :nombreUsuario")
    Optional<Perfil> buscarPorNombreUsuario(@Param("nombreUsuario") String nombreUsuario);
    @Query("select p from Perfil p where p.idUsuario = :idUsuario")
    Optional<Perfil> buscarPorIdUsuario(@Param("idUsuario") UUID idUsuario);
    @Query("select p from Perfil p where p.correoAutenticacion = :correo")
    Optional<Perfil> buscarPorCorreo(@Param("correo") String correo);
    @Query("select p from Perfil p where p.estadoRegistro = com.example.juntavecinal.usuarios.model.EstadoRegistro.PENDIENTE order by p.creadoEn, p.idUsuario")
    Slice<Perfil> buscarPendientes(Pageable pagina);
    Perfil saveAndFlush(Perfil perfil);
}
