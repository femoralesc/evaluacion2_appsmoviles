package com.example.juntavecinal.usuarios.servicio;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import java.util.Locale;
import java.util.UUID;

@Service
public class ServicioSesiones {
    private final RepositorioPerfiles perfiles;
    private final RepositorioAutenticacion autenticacion;
    private final ServicioPerfiles servicioPerfiles;
    private final JwtDecoder decodificador;
    public ServicioSesiones(RepositorioPerfiles perfiles, RepositorioAutenticacion autenticacion,
                            ServicioPerfiles servicioPerfiles, JwtDecoder decodificador) {
        this.perfiles = perfiles;
        this.autenticacion = autenticacion;
        this.servicioPerfiles = servicioPerfiles;
        this.decodificador = decodificador;
    }
    public SesionIniciada iniciarSesion(SolicitudAcceso solicitud) {
        var perfil = perfiles.buscarPorNombreUsuario(solicitud.nombreUsuario().trim().toLowerCase(Locale.ROOT))
            .filter(Perfil::estaActivo).orElseThrow(FalloServicio::accesoInvalido);
        TokensSupabase tokens;
        try {
            tokens = autenticacion.iniciarSesion(perfil.obtenerCorreoAutenticacion(), solicitud.contrasena());
        } catch (FalloServicio error) {
            if (error.obtenerEstado() == HttpStatus.UNAUTHORIZED) throw FalloServicio.accesoInvalido();
            throw error;
        }
        var idAutenticado = obtenerIdentidad(tokens);
        if (!perfil.obtenerIdUsuario().equals(idAutenticado)) throw FalloServicio.dependenciaNoDisponible();
        return crearSesion(tokens, servicioPerfiles.obtenerPerfilActivo(idAutenticado));
    }
    public SesionIniciada renovarSesion(SolicitudRenovacion solicitud) {
        var tokens = autenticacion.renovarSesion(solicitud.tokenRenovacion());
        return crearSesion(tokens, servicioPerfiles.obtenerPerfilActivo(obtenerIdentidad(tokens)));
    }
    public void cerrarSesion(String tokenAcceso) { autenticacion.cerrarSesion(tokenAcceso); }
    private UUID obtenerIdentidad(TokensSupabase tokens) {
        try {
            return UUID.fromString(decodificador.decode(tokens.tokenAcceso()).getSubject());
        } catch (JwtException | IllegalArgumentException error) {
            throw FalloServicio.dependenciaNoDisponible();
        }
    }
    private SesionIniciada crearSesion(TokensSupabase tokens, Perfil perfil) {
        return new SesionIniciada(tokens.tokenAcceso(), tokens.tokenRenovacion(), tokens.expiraEnSegundos(), perfil.obtenerPerfilPublico());
    }
}
