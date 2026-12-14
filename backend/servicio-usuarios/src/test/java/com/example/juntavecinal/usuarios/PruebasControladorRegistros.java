package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.configuracion.*;
import com.example.juntavecinal.usuarios.controlador.ControladorRegistros;
import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.seguridad.EscritorErrores;
import com.example.juntavecinal.usuarios.servicio.ServicioRegistros;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ControladorRegistros.class)
@Import({ConfiguracionSeguridad.class, EscritorErrores.class})
@EnableConfigurationProperties(PropiedadesServiciosInternos.class)
@TestPropertySource(properties = "spring.config.import=")
class PruebasControladorRegistros {
    @Autowired private MockMvc interfaz;
    @MockitoBean private ServicioRegistros registros;
    @MockitoBean private JwtDecoder decodificador;
    private static final String FORMULARIO = "{\"nombre\":\"Persona\",\"nombreUsuario\":\"persona\",\"correo\":\"persona@example.invalid\",\"contrasena\":\"clave-larga-de-prueba\"}";
    @Test void formularioPublicoValidoNoEntregaTokens() throws Exception {
        when(registros.registrar(any())).thenReturn(new ResultadoRegistro("CONFIRMAR_CORREO", "Revisa tu correo.", null));
        interfaz.perform(post("/api/v1/registros").contentType(MediaType.APPLICATION_JSON).content(FORMULARIO))
            .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CONFIRMAR_CORREO"))
            .andExpect(jsonPath("$.tokenAcceso").doesNotExist()).andExpect(header().string("Cache-Control", "no-store"));
    }
    @Test void registroNoAceptaElegirRolNiActividad() throws Exception {
        interfaz.perform(post("/api/v1/registros").contentType(MediaType.APPLICATION_JSON).content(FORMULARIO.replace("}", ",\"rol\":\"DIRECTIVA\",\"activo\":true}")))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(registros);
    }
    @Test void listaYDecisionExigenAutenticacion() throws Exception {
        interfaz.perform(get("/api/v1/registros")).andExpect(status().isUnauthorized());
        interfaz.perform(patch("/api/v1/registros/00000000-0000-0000-0000-000000000001/decision").contentType(MediaType.APPLICATION_JSON)
            .content("{\"estado\":\"APROBADA\",\"version\":0}")).andExpect(status().isUnauthorized());
        verifyNoInteractions(registros);
    }
    @Test void formularioVacioRechazaCamposAntesDeLlamarAuth() throws Exception {
        interfaz.perform(post("/api/v1/registros").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erroresCampos.contrasena").exists());
        verifyNoInteractions(registros);
    }
    @Test void registroTieneLimitePorDireccion() throws Exception {
        when(registros.registrar(any())).thenReturn(new ResultadoRegistro("CONFIRMAR_CORREO", "Revisa tu correo.", null));
        for(int intento=0; intento<20; intento++) interfaz.perform(post("/api/v1/registros").servletPath("/api/v1/registros")
            .with(solicitud -> { solicitud.setRemoteAddr("192.0.2.50"); return solicitud; }).contentType(MediaType.APPLICATION_JSON).content(FORMULARIO)).andExpect(status().isOk());
        interfaz.perform(post("/api/v1/registros").servletPath("/api/v1/registros")
            .with(solicitud -> { solicitud.setRemoteAddr("192.0.2.50"); return solicitud; }).contentType(MediaType.APPLICATION_JSON).content(FORMULARIO))
            .andExpect(status().isTooManyRequests());
    }
}
