package com.example.juntavecinal.reservas.seguridad;
import com.example.juntavecinal.reservas.configuracion.PropiedadesServiciosInternos;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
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
    public FiltroServicioInterno(PropiedadesServiciosInternos propiedades, EscritorErrores errores) { this.propiedades = propiedades; this.errores = errores; }
    @Override protected void doFilterInternal(HttpServletRequest solicitud, HttpServletResponse respuesta, FilterChain cadena)
        throws ServletException, IOException {
        String recibida = solicitud.getHeader("X-Clave-Servicio");
        String configurada = propiedades.claveFinanzas();
        if (recibida == null || configurada == null || configurada.length() < 32
            || !MessageDigest.isEqual(recibida.getBytes(StandardCharsets.UTF_8), configurada.getBytes(StandardCharsets.UTF_8))) {
            errores.escribir(respuesta, 401, "SERVICIO_NO_AUTORIZADO", "El servicio no está autorizado.");
            return;
        }
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(new UsernamePasswordAuthenticationToken("FINANZAS", null, List.of(new SimpleGrantedAuthority("SERVICIO_INTERNO"))));
        SecurityContextHolder.setContext(contexto);
        cadena.doFilter(solicitud, respuesta);
    }
}
