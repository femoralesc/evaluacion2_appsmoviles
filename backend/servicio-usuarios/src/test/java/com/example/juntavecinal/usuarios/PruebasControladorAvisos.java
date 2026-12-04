package com.example.juntavecinal.usuarios;
import com.example.juntavecinal.usuarios.configuracion.*;
import com.example.juntavecinal.usuarios.controlador.ControladorAvisos;
import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.seguridad.EscritorErrores;
import com.example.juntavecinal.usuarios.servicio.*;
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
import java.util.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ControladorAvisos.class)
@Import({ConfiguracionSeguridad.class,EscritorErrores.class})
@EnableConfigurationProperties(PropiedadesServiciosInternos.class)
@TestPropertySource(properties={"spring.config.import=","servicios.internos.clave-reservas=reservas-clave-prueba-de-mas-de-32-caracteres",
    "servicios.internos.clave-finanzas=finanzas-clave-prueba-de-mas-de-32-caracteres"})
class PruebasControladorAvisos {
    @Autowired private MockMvc interfaz;
    @MockitoBean private ServicioAvisos servicio;
    @MockitoBean private JwtDecoder decodificador;
    private String evento(UUID id) { return "{\"idEvento\":\""+id+"\",\"tipoEvento\":\"RESERVA_SOLICITADA\",\"datos\":{}}"; }
    @Test void laBandejaExigeSesion() throws Exception {
        interfaz.perform(get("/api/v1/avisos")).andExpect(status().isUnauthorized());verifyNoInteractions(servicio);
    }
    @Test void usaElDestinatarioDelTokenYNoUnParametro() throws Exception {
        UUID id=UUID.randomUUID();
        when(servicio.listar(id,0,20,false)).thenReturn(new BandejaAvisos(List.of(),0,20,0,0));
        interfaz.perform(get("/api/v1/avisos?idUsuario="+UUID.randomUUID()).with(jwt().jwt(valor->valor.subject(id.toString()))))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.noLeidos").value(0));
        verify(servicio).listar(id,0,20,false);
    }
    @Test void unaPersonaNoPuedeEmitirEventos() throws Exception {
        interfaz.perform(post("/interno/v1/avisos").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(evento(UUID.randomUUID())))
            .andExpect(status().isUnauthorized());verifyNoInteractions(servicio);
    }
    @Test void elOrigenProcedeDeLaClaveInterna() throws Exception {
        UUID id=UUID.randomUUID();
        when(servicio.recibir(eq("RESERVAS"),any())).thenReturn(new ConfirmacionEvento(id,"RESERVAS",true));
        interfaz.perform(post("/interno/v1/avisos").header("X-Clave-Servicio","reservas-clave-prueba-de-mas-de-32-caracteres")
            .contentType(MediaType.APPLICATION_JSON).content(evento(id))).andExpect(status().isCreated()).andExpect(jsonPath("$.origen").value("RESERVAS"));
    }
    @Test void rechazaElOrigenEnElCuerpo() throws Exception {
        String datos=evento(UUID.randomUUID()).replace("\"datos\":{}","\"datos\":{},\"origen\":\"FINANZAS\"");
        interfaz.perform(post("/interno/v1/avisos").header("X-Clave-Servicio","reservas-clave-prueba-de-mas-de-32-caracteres")
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isBadRequest());verifyNoInteractions(servicio);
    }
    @Test void eventoRepetidoResponde200() throws Exception {
        UUID id=UUID.randomUUID();when(servicio.recibir(anyString(),any())).thenReturn(new ConfirmacionEvento(id,"FINANZAS",false));
        interfaz.perform(post("/interno/v1/avisos").header("X-Clave-Servicio","finanzas-clave-prueba-de-mas-de-32-caracteres")
            .contentType(MediaType.APPLICATION_JSON).content(evento(id))).andExpect(status().isOk());
    }
    @Test void avisoAjenoResponde404() throws Exception {
        when(servicio.marcarLeido(any(),any())).thenThrow(new FalloServicio(org.springframework.http.HttpStatus.NOT_FOUND,"AVISO_NO_ENCONTRADO","No se encontró el aviso."));
        interfaz.perform(patch("/api/v1/avisos/"+UUID.randomUUID()+"/lectura").with(jwt().jwt(valor->valor.subject(UUID.randomUUID().toString()))))
            .andExpect(status().isNotFound());
    }
    @Test void marcarTodosSoloAfectaAlUsuarioDelToken() throws Exception {
        UUID id=UUID.randomUUID();when(servicio.marcarTodos(id)).thenReturn(new ResultadoLectura(2));
        interfaz.perform(patch("/api/v1/avisos/lectura").with(jwt().jwt(valor->valor.subject(id.toString()))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.actualizados").value(2));verify(servicio).marcarTodos(id);
    }
}
