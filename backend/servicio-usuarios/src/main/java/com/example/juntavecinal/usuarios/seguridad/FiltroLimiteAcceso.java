package com.example.juntavecinal.usuarios.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

public class FiltroLimiteAcceso extends OncePerRequestFilter {
    private final LimitadorAcceso limitador;
    private final EscritorErrores errores;
    public FiltroLimiteAcceso(LimitadorAcceso limitador, EscritorErrores errores) {
        this.limitador = limitador;
        this.errores = errores;
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest solicitud) {
        return !"POST".equals(solicitud.getMethod()) || !(solicitud.getServletPath().equals("/api/v1/sesiones")
            || solicitud.getServletPath().equals("/api/v1/sesiones/renovaciones")
            || solicitud.getServletPath().equals("/api/v1/registros"));
    }
    @Override protected void doFilterInternal(HttpServletRequest solicitud, HttpServletResponse respuesta, FilterChain cadena)
        throws ServletException, IOException {
        // No se confía en cabeceras de proxy enviadas por el cliente.
        if (!limitador.permitir(solicitud.getRemoteAddr())) {
            respuesta.setHeader("Retry-After", "60");
            errores.escribir(respuesta, 429, "LIMITE_DE_INTENTOS", "Demasiados intentos. Espera un minuto.");
            return;
        }
        cadena.doFilter(solicitud, respuesta);
    }
}
