package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.*;
import com.example.juntavecinal.usuarios.servicio.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PruebasServicioSesiones {
    private final UUID id = UUID.randomUUID();
    private final RepositorioPerfiles perfiles = mock(RepositorioPerfiles.class);
    private final RepositorioAutenticacion autenticacion = mock(RepositorioAutenticacion.class);
    private final JwtDecoder decodificador = mock(JwtDecoder.class);
    private final ServicioSesiones servicio = new ServicioSesiones(perfiles, autenticacion, new ServicioPerfiles(perfiles), decodificador);
    private final Perfil perfil = new Perfil(id, "vecino", "Vecino de prueba", "vecino@example.invalid", RolUsuario.VECINO, true);
    private final TokensSupabase tokens = new TokensSupabase("acceso-prueba", "renovacion-prueba", 3600);

    @BeforeEach void preparar() {
        when(perfiles.buscarPorNombreUsuario("vecino")).thenReturn(Optional.of(perfil));
        when(perfiles.buscarPorIdUsuario(id)).thenReturn(Optional.of(perfil));
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenReturn(tokens);
        when(autenticacion.renovarSesion("anterior")).thenReturn(tokens);
        when(decodificador.decode(tokens.tokenAcceso())).thenReturn(Jwt.withTokenValue("prueba")
            .header("alg", "ES256").subject(id.toString()).claim("role", "ADMINISTRADOR").build());
    }
    @Test void normalizaElNombreYObtieneElRolDelPerfil() {
        var resultado = servicio.iniciarSesion(new SolicitudAcceso(" Vecino ", "clave-prueba"));
        assertEquals(RolUsuario.VECINO, resultado.perfil().rol());
        assertEquals(id, resultado.perfil().idUsuario());
        verify(autenticacion).iniciarSesion("vecino@example.invalid", "clave-prueba");
    }
    @Test void usuarioInexistenteRecibeErrorGenerico() {
        when(perfiles.buscarPorNombreUsuario("nadie")).thenReturn(Optional.empty());
        var error = assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("nadie", "clave-prueba")));
        assertEquals(HttpStatus.UNAUTHORIZED, error.obtenerEstado());
        assertEquals("Usuario o contraseña incorrectos.", error.getMessage());
        verifyNoInteractions(autenticacion);
    }
    @Test void contrasenaIncorrectaUsaElMismoError() {
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenThrow(new FalloServicio(HttpStatus.UNAUTHORIZED, "ORIGEN", "Detalle privado"));
        var error = assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("vecino", "incorrecta")));
        assertEquals("Usuario o contraseña incorrectos.", error.getMessage());
    }
    @Test void perfilInactivoNoIniciaSesion() {
        when(perfiles.buscarPorNombreUsuario("vecino")).thenReturn(Optional.of(
            new Perfil(id, "vecino", "Prueba", "vecino@example.invalid", RolUsuario.VECINO, false)));
        assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("vecino", "clave-prueba")));
        verifyNoInteractions(autenticacion);
    }
    @Test void rechazaTokenDeOtraIdentidad() {
        when(decodificador.decode(tokens.tokenAcceso())).thenReturn(Jwt.withTokenValue("otro")
            .header("alg", "ES256").subject(UUID.randomUUID().toString()).build());
        var error = assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("vecino", "clave-prueba")));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.obtenerEstado());
    }
    @Test void rechazaTokensQueNoPasanValidacion() {
        when(decodificador.decode(tokens.tokenAcceso())).thenThrow(new JwtException("firma inválida"));
        assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("vecino", "clave-prueba")));
    }
    @Test void renovacionDevuelveAmbosTokensNuevos() {
        var resultado = servicio.renovarSesion(new SolicitudRenovacion("anterior"));
        assertEquals("acceso-prueba", resultado.tokenAcceso());
        assertEquals("renovacion-prueba", resultado.tokenRenovacion());
    }
    @Test void renovacionRechazaPerfilDesactivado() {
        when(perfiles.buscarPorIdUsuario(id)).thenReturn(Optional.of(
            new Perfil(id, "vecino", "Prueba", "vecino@example.invalid", RolUsuario.VECINO, false)));
        var error = assertThrows(FalloServicio.class, () -> servicio.renovarSesion(new SolicitudRenovacion("anterior")));
        assertEquals(HttpStatus.FORBIDDEN, error.obtenerEstado());
    }
    @Test void cierreRevocaLaSesionSolicitada() {
        servicio.cerrarSesion("acceso-prueba");
        verify(autenticacion).cerrarSesion("acceso-prueba");
    }
    @Test void lasRepresentacionesNoRevelanCredenciales() {
        assertFalse(new SolicitudAcceso("vecino", "secreto-real").toString().contains("secreto-real"));
        assertFalse(new SolicitudRenovacion("token-privado").toString().contains("token-privado"));
        assertFalse(tokens.toString().contains(tokens.tokenAcceso()));
    }
    @Test void cuentaPendienteSoloMuestraEstadoTrasComprobarLaContrasena() {
        var pendiente = Perfil.vecinoPendiente(id, new SolicitudRegistro("Persona", "vecino", "vecino@example.invalid", "clave-larga-prueba"));
        when(perfiles.buscarPorNombreUsuario("vecino")).thenReturn(Optional.of(pendiente));
        when(perfiles.buscarPorIdUsuario(id)).thenReturn(Optional.of(pendiente));
        var error = assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("vecino", "clave-larga-prueba")));
        assertEquals("CUENTA_PENDIENTE", error.obtenerCodigo());
        verify(autenticacion).cerrarSesion(tokens.tokenAcceso());
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenThrow(FalloServicio.accesoInvalido());
        assertEquals("ACCESO_INVALIDO", assertThrows(FalloServicio.class, () -> servicio.iniciarSesion(new SolicitudAcceso("vecino", "incorrecta"))).obtenerCodigo());
    }
}
