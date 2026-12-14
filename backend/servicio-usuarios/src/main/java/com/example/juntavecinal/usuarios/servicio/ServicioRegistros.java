package com.example.juntavecinal.usuarios.servicio;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class ServicioRegistros {
    private final RepositorioAutenticacion autenticacion;
    private final ServicioRegistroPerfiles registros;
    private final ServicioPerfiles servicioPerfiles;
    private final RepositorioPerfiles perfiles;
    private final JwtDecoder decodificador;
    public ServicioRegistros(RepositorioAutenticacion autenticacion, ServicioRegistroPerfiles registros,
        ServicioPerfiles servicioPerfiles, RepositorioPerfiles perfiles, JwtDecoder decodificador) {
        this.autenticacion = autenticacion; this.registros = registros;
        this.servicioPerfiles = servicioPerfiles; this.perfiles = perfiles; this.decodificador = decodificador;
    }

    public ResultadoRegistro registrar(SolicitudRegistro solicitud) {
        TokensSupabase tokens;
        try { tokens = autenticacion.iniciarSesion(solicitud.correo(), solicitud.contrasena()); }
        catch (FalloServicio error) {
            if (error.obtenerEstado() != HttpStatus.UNAUTHORIZED) throw error;
            tokens = autenticacion.solicitarAlta(solicitud.correo(), solicitud.contrasena());
            if (tokens == null) return new ResultadoRegistro("CONFIRMAR_CORREO",
                "Revisa tu correo y abre el enlace de confirmación. Luego vuelve aquí y pulsa Completar solicitud. Si ya tienes cuenta, usa Iniciar sesión.", null);
        }
        try {
            var identidad = autenticacion.obtenerIdentidadRegistro(tokens.tokenAcceso());
            var jwt = decodificador.decode(tokens.tokenAcceso());
            if (!identidad.idUsuario().toString().equals(jwt.getSubject()) || !identidad.correo().equalsIgnoreCase(solicitud.correo()))
                throw FalloServicio.dependenciaNoDisponible();
            if (!identidad.correoConfirmado())
                throw new FalloServicio(HttpStatus.FORBIDDEN, "CORREO_NO_CONFIRMADO", "Confirma tu correo antes de completar la solicitud.");
            Perfil perfil;
            try { perfil = registros.completar(identidad.idUsuario(), solicitud); }
            catch (DataIntegrityViolationException error) {
                throw new FalloServicio(HttpStatus.CONFLICT, "REGISTRO_MODIFICADO", "No se pudo completar la solicitud. Revisa el nombre de usuario y vuelve a intentar.");
            }
            String mensaje = switch (perfil.obtenerEstadoRegistro()) {
                case PENDIENTE -> "Tu solicitud está pendiente de aprobación por Directiva. Podrás ingresar cuando sea aprobada.";
                case APROBADA -> "Tu cuenta ya está registrada. Inicia sesión con tu nombre de usuario.";
                case RECHAZADA -> "Tu solicitud fue rechazada. Contacta con Directiva para conocer el motivo.";
            };
            return new ResultadoRegistro(perfil.obtenerEstadoRegistro().name(), mensaje, perfil.obtenerNombreUsuario());
        } catch (JwtException | IllegalArgumentException error) { throw FalloServicio.dependenciaNoDisponible(); }
        finally {
            // Este acceso comprueba las credenciales de Auth; no abre una sesión de la aplicación.
            try { autenticacion.cerrarSesion(tokens.tokenAcceso()); } catch (FalloServicio ignorado) { }
        }
    }

    public PaginaRegistros pendientes(UUID responsable, int pagina) {
        var perfil = servicioPerfiles.obtenerPerfilActivo(responsable);
        if (perfil.obtenerPerfilPublico().rol() != RolUsuario.DIRECTIVA)
            throw new FalloServicio(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "Solo Directiva puede revisar cuentas de vecinos.");
        if (pagina < 0 || pagina > 10000) throw new FalloServicio(HttpStatus.BAD_REQUEST, "PAGINA_INVALIDA", "La página no es válida.");
        var consulta = PageRequest.of(pagina, 20);
        var elementos = perfiles.buscarPendientes(consulta);
        return new PaginaRegistros(elementos.stream().map(Perfil::obtenerRegistro).toList(), pagina, elementos.hasNext());
    }

    public RegistroVecino decidir(UUID responsable, UUID idUsuario, DecisionRegistro decision) {
        return registros.decidir(responsable, idUsuario, decision);
    }
}
