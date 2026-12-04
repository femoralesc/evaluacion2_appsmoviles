package com.example.juntavecinal.usuarios.seguridad;

import com.example.juntavecinal.usuarios.configuracion.PropiedadesServiciosInternos;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

public class FiltroServicioInterno extends OncePerRequestFilter {
    private final PropiedadesServiciosInternos propiedades;
    private final EscritorErrores errores;
    public FiltroServicioInterno(PropiedadesServiciosInternos propiedades, EscritorErrores errores) {
        this.propiedades = propiedades;
        this.errores = errores;
    }
    @Override protected void doFilterInternal(HttpServletRequest solicitud, HttpServletResponse respuesta, FilterChain cadena)
        throws ServletException, IOException {
        String recibida = solicitud.getHeader("X-Clave-Servicio");
        String servicio = coincide(recibida, propiedades.claveReservas()) ? "RESERVAS"
            : coincide(recibida, propiedades.claveFinanzas()) ? "FINANZAS" : null;
        if (servicio == null) {
            errores.escribir(respuesta, 401, "SERVICIO_NO_AUTORIZADO", "El servicio no está autorizado.");
            return;
        }
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(new UsernamePasswordAuthenticationToken(servicio, null,
            List.of(new SimpleGrantedAuthority("SERVICIO_INTERNO"))));
        SecurityContextHolder.setContext(contexto);
        cadena.doFilter(solicitud, respuesta);
    }
    private boolean coincide(String recibida, String configurada) {
        return recibida != null && configurada != null && configurada.length() >= 32
            && MessageDigest.isEqual(recibida.getBytes(StandardCharsets.UTF_8), configurada.getBytes(StandardCharsets.UTF_8));
    }
}
