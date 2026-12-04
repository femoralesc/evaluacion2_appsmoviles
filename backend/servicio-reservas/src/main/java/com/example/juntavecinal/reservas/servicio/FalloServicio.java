package com.example.juntavecinal.reservas.servicio;

import org.springframework.http.HttpStatus;

public class FalloServicio extends RuntimeException {
    private final HttpStatus estado;
    private final String codigo;
    public FalloServicio(HttpStatus estado, String codigo, String mensaje) {
        super(mensaje);
        this.estado = estado;
        this.codigo = codigo;
    }
    public HttpStatus obtenerEstado() { return estado; }
    public String obtenerCodigo() { return codigo; }
    public static FalloServicio accesoInvalido() {
        return new FalloServicio(HttpStatus.UNAUTHORIZED, "ACCESO_INVALIDO", "Usuario o contraseña incorrectos.");
    }
    public static FalloServicio dependenciaNoDisponible() {
        return new FalloServicio(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE", "No se pudo completar la operación. Inténtalo nuevamente.");
    }
}

