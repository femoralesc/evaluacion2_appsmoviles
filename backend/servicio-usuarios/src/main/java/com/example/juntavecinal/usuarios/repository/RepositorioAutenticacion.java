package com.example.juntavecinal.usuarios.repository;

import com.example.juntavecinal.usuarios.model.TokensSupabase;
import com.example.juntavecinal.usuarios.model.IdentidadRegistro;

public interface RepositorioAutenticacion {
    TokensSupabase iniciarSesion(String correo, String contrasena);
    TokensSupabase renovarSesion(String tokenRenovacion);
    void cerrarSesion(String tokenAcceso);
    TokensSupabase solicitarAlta(String correo, String contrasena);
    IdentidadRegistro obtenerIdentidadRegistro(String tokenAcceso);
}
