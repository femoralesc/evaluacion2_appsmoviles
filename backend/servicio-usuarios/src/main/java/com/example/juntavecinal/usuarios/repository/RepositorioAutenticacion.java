package com.example.juntavecinal.usuarios.repository;

import com.example.juntavecinal.usuarios.model.TokensSupabase;

public interface RepositorioAutenticacion {
    TokensSupabase iniciarSesion(String correo, String contrasena);
    TokensSupabase renovarSesion(String tokenRenovacion);
    void cerrarSesion(String tokenAcceso);
}
