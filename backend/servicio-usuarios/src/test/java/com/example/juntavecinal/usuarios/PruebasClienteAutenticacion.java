package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.repository.ClienteAutenticacionSupabase;
import com.example.juntavecinal.usuarios.servicio.FalloServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PruebasClienteAutenticacion {
    private MockRestServiceServer servidor;
    private ClienteAutenticacionSupabase cliente;
    @BeforeEach void preparar() {
        var constructor = RestClient.builder().baseUrl("https://auth.example.invalid/auth/v1").defaultHeader("apikey", "publicable-prueba");
        servidor = MockRestServiceServer.bindTo(constructor).build();
        cliente = new ClienteAutenticacionSupabase(constructor.build());
    }
    @Test void enviaCredencialesYLeeLosTokensDeSupabase() {
        servidor.expect(requestTo("https://auth.example.invalid/auth/v1/token?grant_type=password"))
            .andExpect(method(HttpMethod.POST)).andExpect(header("apikey", "publicable-prueba"))
            .andExpect(content().json("{\"email\":\"vecino@example.invalid\",\"password\":\"clave-prueba\"}"))
            .andRespond(withSuccess("{\"access_token\":\"acceso\",\"refresh_token\":\"renovacion\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        var tokens = cliente.iniciarSesion("vecino@example.invalid", "clave-prueba");
        assertEquals("acceso", tokens.tokenAcceso());
        assertEquals("renovacion", tokens.tokenRenovacion());
        servidor.verify();
    }
    @Test void convierteElRechazoDeCredencialesEn401() {
        servidor.expect(anything()).andRespond(withStatus(HttpStatus.BAD_REQUEST).body("Detalle privado"));
        var error = assertThrows(FalloServicio.class, () -> cliente.iniciarSesion("correo", "clave"));
        assertEquals(HttpStatus.UNAUTHORIZED, error.obtenerEstado());
        assertFalse(error.getMessage().contains("Detalle privado"));
    }
    @Test void convierteLaCaidaDelProveedorEn503() {
        servidor.expect(anything()).andRespond(withServerError());
        var error = assertThrows(FalloServicio.class, () -> cliente.renovarSesion("anterior"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.obtenerEstado());
    }
    @Test void conservaElLimiteDeIntentosDelProveedor() {
        servidor.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        var error = assertThrows(FalloServicio.class, () -> cliente.renovarSesion("anterior"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.obtenerEstado());
    }
    @Test void rechazaRespuestasIncompletas() {
        servidor.expect(anything()).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
            assertThrows(FalloServicio.class, () -> cliente.renovarSesion("anterior")).obtenerEstado());
    }
    @Test void renuevaConElTokenAnterior() {
        servidor.expect(requestTo("https://auth.example.invalid/auth/v1/token?grant_type=refresh_token"))
            .andExpect(content().json("{\"refresh_token\":\"anterior\"}"))
            .andRespond(withSuccess("{\"access_token\":\"nuevo\",\"refresh_token\":\"rotado\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        assertEquals("rotado", cliente.renovarSesion("anterior").tokenRenovacion());
        servidor.verify();
    }
    @Test void cierraSoloLaSesionActual() {
        servidor.expect(requestTo("https://auth.example.invalid/auth/v1/logout?scope=local"))
            .andExpect(header("Authorization", "Bearer acceso")).andRespond(withNoContent());
        cliente.cerrarSesion("acceso");
        servidor.verify();
    }
    @Test void signupNoConvierteUnaIdentidadOcultaEnPerfil() {
        servidor.expect(requestTo("https://auth.example.invalid/auth/v1/signup"))
            .andExpect(method(HttpMethod.POST)).andExpect(content().json("{\"email\":\"persona@example.invalid\",\"password\":\"clave-larga-prueba\"}"))
            .andRespond(withSuccess("{\"id\":\"00000000-0000-0000-0000-000000000099\",\"identities\":[]}", MediaType.APPLICATION_JSON));
        cliente.solicitarAlta("persona@example.invalid", "clave-larga-prueba");
        servidor.verify();
    }
    @Test void identidadDeRegistroExigeElTokenYLeeConfirmacionReal() {
        servidor.expect(requestTo("https://auth.example.invalid/auth/v1/user"))
            .andExpect(header("Authorization", "Bearer acceso-prueba"))
            .andRespond(withSuccess("{\"id\":\"00000000-0000-0000-0000-000000000099\",\"email\":\"persona@example.invalid\",\"email_confirmed_at\":\"2026-12-14T12:00:00Z\",\"user_metadata\":{\"rol\":\"DIRECTIVA\"}}", MediaType.APPLICATION_JSON));
        var identidad = cliente.obtenerIdentidadRegistro("acceso-prueba");
        assertTrue(identidad.correoConfirmado());
        servidor.verify();
    }
    @Test void identidadSinConfirmacionNoSeConsideraVerificada() {
        servidor.expect(anything()).andRespond(withSuccess("{\"id\":\"00000000-0000-0000-0000-000000000099\",\"email\":\"persona@example.invalid\"}", MediaType.APPLICATION_JSON));
        assertFalse(cliente.obtenerIdentidadRegistro("acceso-prueba").correoConfirmado());
    }
    @Test void signupSinConfirmacionEntregaTokensParaValidarLaIdentidadEnElServidor() {
        servidor.expect(requestTo("https://auth.example.invalid/auth/v1/signup"))
            .andRespond(withSuccess("{\"access_token\":\"acceso-alta\",\"refresh_token\":\"renovacion-alta\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        assertEquals("acceso-alta", cliente.solicitarAlta("persona@example.invalid", "clave-larga-prueba").tokenAcceso());
        servidor.verify();
    }
}
