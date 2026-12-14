package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.*;
import com.example.juntavecinal.usuarios.servicio.*;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PruebasServicioRegistros {
    private final UUID id = UUID.randomUUID();
    private final RepositorioPerfiles perfiles = mock(RepositorioPerfiles.class);
    private final RepositorioAutenticacion autenticacion = mock(RepositorioAutenticacion.class);
    private final JwtDecoder decodificador = mock(JwtDecoder.class);
    private final ServicioRegistroPerfiles escritura = new ServicioRegistroPerfiles(perfiles);
    private final ServicioRegistros servicio = new ServicioRegistros(autenticacion, escritura, new ServicioPerfiles(perfiles), perfiles, decodificador);
    private final SolicitudRegistro solicitud = new SolicitudRegistro(" Persona Prueba ", " Persona.Prueba ", " PERSONA@example.invalid ", "clave-larga-de-prueba");
    private final TokensSupabase tokens = new TokensSupabase("acceso-prueba", "renovacion-prueba", 3600);

    @BeforeEach void preparar() {
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenReturn(tokens);
        when(autenticacion.obtenerIdentidadRegistro(tokens.tokenAcceso())).thenReturn(new IdentidadRegistro(id, solicitud.correo(), true));
        when(decodificador.decode(tokens.tokenAcceso())).thenReturn(Jwt.withTokenValue("prueba").header("alg", "ES256").subject(id.toString()).build());
        when(perfiles.saveAndFlush(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
    }
    @Test void solicitaCorreoSinCrearPerfilNiConfiarEnElResultadoDeSignup() {
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenThrow(FalloServicio.accesoInvalido());
        var resultado = servicio.registrar(solicitud);
        assertEquals("CONFIRMAR_CORREO", resultado.estado());
        assertNull(resultado.nombreUsuario());
        verify(autenticacion).solicitarAlta("persona@example.invalid", "clave-larga-de-prueba");
        verifyNoInteractions(perfiles, decodificador);
    }
    @Test void creaSoloVecinoPendienteConCorreoConfirmadoYNoDevuelveTokens() {
        var resultado = servicio.registrar(solicitud);
        assertEquals("PENDIENTE", resultado.estado());
        verify(perfiles).saveAndFlush(argThat(perfil -> !perfil.estaActivo() && perfil.obtenerPerfilPublico().rol() == RolUsuario.VECINO
            && perfil.obtenerEstadoRegistro() == EstadoRegistro.PENDIENTE && perfil.obtenerNombreUsuario().equals("persona.prueba")));
        verify(autenticacion).cerrarSesion(tokens.tokenAcceso());
        assertFalse(resultado.toString().contains(tokens.tokenAcceso()));
    }
    @Test void noCreaPerfilSiElCorreoNoEstaConfirmado() {
        when(autenticacion.obtenerIdentidadRegistro(anyString())).thenReturn(new IdentidadRegistro(id, solicitud.correo(), false));
        assertEquals("CORREO_NO_CONFIRMADO", assertThrows(FalloServicio.class, () -> servicio.registrar(solicitud)).obtenerCodigo());
        verifyNoInteractions(perfiles);
        verify(autenticacion).cerrarSesion(tokens.tokenAcceso());
    }
    @Test void noVinculaUnCorreoDistintoNiUnTokenDeOtraIdentidad() {
        when(autenticacion.obtenerIdentidadRegistro(anyString())).thenReturn(new IdentidadRegistro(UUID.randomUUID(), solicitud.correo(), true));
        assertThrows(FalloServicio.class, () -> servicio.registrar(solicitud));
        verifyNoInteractions(perfiles);
    }
    @Test void repetirRegistroNoReabreRechazoNiCambiaNombreORol() {
        var anterior = Perfil.vecinoPendiente(id, solicitud);
        anterior.decidirRegistro(EstadoRegistro.RECHAZADA, "Validación de residencia", UUID.randomUUID());
        when(perfiles.buscarPorIdUsuario(id)).thenReturn(Optional.of(anterior));
        assertEquals("RECHAZADA", servicio.registrar(new SolicitudRegistro("Otro nombre", "otro.usuario", solicitud.correo(), solicitud.contrasena())).estado());
        verify(perfiles, never()).saveAndFlush(any());
        assertEquals("persona.prueba", anterior.obtenerNombreUsuario());
    }
    @Test void nombreOcupadoPermiteCorregirElFormularioSinCambiarOtraCuenta() {
        when(perfiles.buscarPorNombreUsuario("persona.prueba")).thenReturn(Optional.of(new Perfil(UUID.randomUUID(), "persona.prueba", "Otra persona", "otra@example.invalid", RolUsuario.VECINO, true)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(FalloServicio.class, () -> servicio.registrar(solicitud)).obtenerEstado());
        verify(perfiles, never()).saveAndFlush(any());
    }
    @Test void unaCaidaDeAuthNoSeInterpretaComoCuentaNueva() {
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenThrow(FalloServicio.dependenciaNoDisponible());
        assertThrows(FalloServicio.class, () -> servicio.registrar(solicitud));
        verify(autenticacion, never()).solicitarAlta(anyString(), anyString());
    }
    @Test void altaSinConfirmacionDeCorreoIgualmenteQuedaPendienteDeDirectiva() {
        when(autenticacion.iniciarSesion(anyString(), anyString())).thenThrow(FalloServicio.accesoInvalido());
        when(autenticacion.solicitarAlta(anyString(), anyString())).thenReturn(tokens);
        assertEquals("PENDIENTE", servicio.registrar(solicitud).estado());
        verify(autenticacion).cerrarSesion(tokens.tokenAcceso());
    }
    @Test void credencialesNoAparecenEnRepresentaciones() {
        assertFalse(solicitud.toString().contains(solicitud.contrasena()));
        assertFalse(solicitud.toString().contains(solicitud.correo()));
    }
}
