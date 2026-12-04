package com.example.juntavecinal.reservas;
import com.example.juntavecinal.reservas.configuracion.*;
import com.example.juntavecinal.reservas.controlador.ControladorReservas;
import com.example.juntavecinal.reservas.model.*;
import com.example.juntavecinal.reservas.servicio.ServicioReservas;
import com.example.juntavecinal.reservas.seguridad.EscritorErrores;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import java.util.*;
import java.time.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@WebMvcTest(ControladorReservas.class)
@Import({ConfiguracionSeguridad.class,EscritorErrores.class})
@EnableConfigurationProperties(PropiedadesServiciosInternos.class)
@TestPropertySource(properties={"spring.config.import=","servicios.internos.clave-finanzas=finanzas-prueba-clave-interna-de-32-caracteres"})
class PruebasControladorReservas {
    @Autowired private MockMvc interfaz;
    @MockitoBean private ServicioReservas servicio;
    @MockitoBean private JwtDecoder decodificador;
    @Test void listaExigeSesion() throws Exception {
        interfaz.perform(get("/api/v1/reservas")).andExpect(status().isUnauthorized());
    }
    @Test void validaCamposDelFormulario() throws Exception {
        interfaz.perform(post("/api/v1/reservas").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erroresCampos.fecha").exists())
            .andExpect(jsonPath("$.erroresCampos.hora").exists()).andExpect(jsonPath("$.erroresCampos.motivo").exists());
        verifyNoInteractions(servicio);
    }
    @Test void modificarExigeVersion() throws Exception {
        interfaz.perform(put("/api/v1/reservas/"+UUID.randomUUID()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"fecha\":\"2026-12-10\",\"hora\":\"09:00\",\"motivo\":\"Taller\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erroresCampos.version").exists());
    }
    @Test void disponibilidadExigeFecha() throws Exception {
        interfaz.perform(get("/api/v1/disponibilidad").with(jwt())).andExpect(status().isBadRequest());
    }
    @Test void usaLaIdentidadDelTokenAlSolicitar() throws Exception {
        UUID usuario=UUID.randomUUID(), id=UUID.randomUUID();
        var vista=new ReservaVista(id,usuario,"Vecino",LocalDate.of(2026,12,10),LocalTime.of(9,0),"Taller",EstadoReserva.PENDIENTE,Instant.now(),0);
        when(servicio.solicitar(eq(usuario),any())).thenReturn(vista);
        interfaz.perform(post("/api/v1/reservas").with(jwt().jwt(valor->valor.subject(usuario.toString())))
            .contentType(MediaType.APPLICATION_JSON).content("{\"fecha\":\"2026-12-10\",\"hora\":\"09:00\",\"motivo\":\"Taller\",\"idSolicitante\":\"inventado\"}"))
            .andExpect(status().isCreated()).andExpect(header().string("Location","/api/v1/reservas/"+id))
            .andExpect(jsonPath("$.idSolicitante").value(usuario.toString()));
    }
    @Test void tokenDePersonaNoAutorizaLaRutaInterna() throws Exception {
        interfaz.perform(get("/interno/v1/reservas/"+UUID.randomUUID()).with(jwt())).andExpect(status().isUnauthorized());
    }
    @Test void finanzasPuedeConsultarConSuClave() throws Exception {
        UUID id=UUID.randomUUID();
        when(servicio.obtenerParaFinanzas(id)).thenReturn(new ReservaVista(id,UUID.randomUUID(),"Vecino",LocalDate.of(2026,12,10),LocalTime.of(9,0),"Taller",EstadoReserva.APROBADA,Instant.now(),1));
        interfaz.perform(get("/interno/v1/reservas/"+id).header("X-Clave-Servicio","finanzas-prueba-clave-interna-de-32-caracteres"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("APROBADA"));
    }
}
