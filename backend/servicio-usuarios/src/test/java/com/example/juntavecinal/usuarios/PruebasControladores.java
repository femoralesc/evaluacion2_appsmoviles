package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.configuracion.*;
import com.example.juntavecinal.usuarios.controlador.*;
import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.seguridad.EscritorErrores;
import com.example.juntavecinal.usuarios.servicio.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ControladorSesiones.class, ControladorUsuarios.class})
@Import({ConfiguracionSeguridad.class, EscritorErrores.class})
@EnableConfigurationProperties(PropiedadesServiciosInternos.class)
@TestPropertySource(properties = {
    "spring.config.import=",
    "servicios.internos.clave-reservas=reservas-clave-prueba-de-mas-de-32-caracteres",
    "servicios.internos.clave-finanzas=finanzas-clave-prueba-de-mas-de-32-caracteres"
})
class PruebasControladores {
    @Autowired private MockMvc interfaz;
    @MockitoBean private ServicioSesiones sesiones;
    @MockitoBean private ServicioPerfiles perfiles;
    @MockitoBean private JwtDecoder decodificador;

    @Test void formularioVacioDevuelveErroresDeCampos() throws Exception {
        interfaz.perform(post("/api/v1/sesiones").contentType(MediaType.APPLICATION_JSON)
            .content("{\"nombreUsuario\":\" \",\"contrasena\":\"\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erroresCampos.nombreUsuario").exists())
            .andExpect(jsonPath("$.erroresCampos.contrasena").exists());
        verifyNoInteractions(sesiones);
    }
    @Test void perfilExigeSesion() throws Exception {
        interfaz.perform(get("/api/v1/usuarios/actual")).andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.codigo").value("SESION_INVALIDA"));
    }
    @Test void tokenInvalidoEsRechazado() throws Exception {
        when(decodificador.decode("invalido")).thenThrow(new org.springframework.security.oauth2.jwt.BadJwtException("inválido"));
        interfaz.perform(get("/api/v1/usuarios/actual").header("Authorization", "Bearer invalido"))
            .andExpect(status().isUnauthorized());
    }
    @Test void perfilPublicoNoExponeElCorreoDeAutenticacion() throws Exception {
        UUID id = UUID.randomUUID();
        when(perfiles.obtenerPerfilActivo(id)).thenReturn(new Perfil(id, "vecino", "Vecino", "privado@example.invalid", RolUsuario.VECINO, true));
        interfaz.perform(get("/api/v1/usuarios/actual").with(jwt().jwt(valor -> valor.subject(id.toString()).claim("role", "ADMINISTRADOR"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("VECINO"))
            .andExpect(jsonPath("$.correoAutenticacion").doesNotExist()).andExpect(header().string("Cache-Control", "no-store"));
    }
    @Test void devuelve503SiLaBaseNoEstaDisponible() throws Exception {
        when(perfiles.obtenerPerfilActivo(any())).thenThrow(new DataAccessResourceFailureException("detalle interno"));
        interfaz.perform(get("/api/v1/usuarios/actual").with(jwt().jwt(valor -> valor.subject(UUID.randomUUID().toString()))))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.mensaje").value("Los datos no están disponibles. Inténtalo nuevamente."));
    }
    @Test void cerrarSesionDevuelve204() throws Exception {
        interfaz.perform(delete("/api/v1/sesiones/actual").with(jwt().jwt(valor -> valor.subject(UUID.randomUUID().toString()))))
            .andExpect(status().isNoContent());
        verify(sesiones).cerrarSesion(anyString());
    }
    @Test void unaSesionDePersonaNoPermiteLlamarRutasInternas() throws Exception {
        interfaz.perform(get("/interno/v1/usuarios/" + UUID.randomUUID() + "/autorizacion").with(jwt()))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(perfiles);
    }
    @Test void claveInternaInvalidaEsRechazada() throws Exception {
        interfaz.perform(get("/interno/v1/usuarios/" + UUID.randomUUID() + "/autorizacion").header("X-Clave-Servicio", "incorrecta"))
            .andExpect(status().isUnauthorized());
    }
    @Test void filtroLimitaIntentosDeAccesoPorDireccion() throws Exception {
        when(sesiones.iniciarSesion(any())).thenThrow(FalloServicio.accesoInvalido());
        for (int intento = 0; intento < 20; intento++) {
            interfaz.perform(post("/api/v1/sesiones").servletPath("/api/v1/sesiones")
                .with(solicitud -> { solicitud.setRemoteAddr("192.0.2.15"); return solicitud; })
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombreUsuario\":\"vecino\",\"contrasena\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized());
        }
        interfaz.perform(post("/api/v1/sesiones").servletPath("/api/v1/sesiones")
            .with(solicitud -> { solicitud.setRemoteAddr("192.0.2.15"); return solicitud; })
            .contentType(MediaType.APPLICATION_JSON).content("{\"nombreUsuario\":\"vecino\",\"contrasena\":\"incorrecta\"}"))
            .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
    }
    @Test void servicioAutorizadoPuedeConsultarLaAutorizacion() throws Exception {
        UUID id = UUID.randomUUID();
        when(perfiles.obtenerPerfil(id)).thenReturn(new Perfil(id, "vecino", "Vecino", "privado@example.invalid", RolUsuario.VECINO, false));
        interfaz.perform(get("/interno/v1/usuarios/" + id + "/autorizacion")
            .header("X-Clave-Servicio", "reservas-clave-prueba-de-mas-de-32-caracteres"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false))
            .andExpect(jsonPath("$.correoAutenticacion").doesNotExist());
    }
}
