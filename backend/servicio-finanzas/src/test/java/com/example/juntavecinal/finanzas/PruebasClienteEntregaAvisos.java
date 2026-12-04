package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.model.EventoPendiente;
import com.example.juntavecinal.finanzas.repository.ClienteEntregaAvisos;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.*;
import tools.jackson.databind.ObjectMapper;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PruebasClienteEntregaAvisos {
    private final RestClient.Builder constructor=RestClient.builder().baseUrl("https://usuarios.example.invalid").defaultHeader("X-Clave-Servicio","clave-solo-de-prueba");
    private final MockRestServiceServer servidor=MockRestServiceServer.bindTo(constructor).build();
    private final ClienteEntregaAvisos cliente=new ClienteEntregaAvisos(constructor.build());
    private final EventoPendiente evento=new EventoPendiente(UUID.randomUUID(),"MOVIMIENTO_REGISTRADO",new ObjectMapper().createObjectNode(),0);
    private String confirmacion(UUID id,String origen) { return "{\"idEvento\":\""+id+"\",\"origen\":\""+origen+"\",\"creado\":true}"; }
    @Test void enviaLaIdentidadYDatosDelEventoYExigeConfirmacion() {
        servidor.expect(requestTo("https://usuarios.example.invalid/interno/v1/avisos")).andExpect(method(HttpMethod.POST))
            .andExpect(header("X-Clave-Servicio","clave-solo-de-prueba")).andExpect(jsonPath("$.idEvento").value(evento.idEvento().toString()))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(confirmacion(evento.idEvento(),"FINANZAS")));
        assertDoesNotThrow(()->cliente.entregar(evento));servidor.verify();
    }
    @Test void aceptaConfirmacionDeUnEventoYaRecibido() {
        servidor.expect(anything()).andRespond(withSuccess(confirmacion(evento.idEvento(),"FINANZAS"),MediaType.APPLICATION_JSON));
        assertDoesNotThrow(()->cliente.entregar(evento));
    }
    @Test void errorRemotoSePropagaParaReintentar() {
        servidor.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThrows(RestClientException.class,()->cliente.entregar(evento));
    }
    @Test void confirmacionDeOtroEventoEsRechazada() {
        servidor.expect(anything()).andRespond(withSuccess(confirmacion(UUID.randomUUID(),"FINANZAS"),MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class,()->cliente.entregar(evento));
    }
    @Test void confirmacionDeOtroOrigenEsRechazada() {
        servidor.expect(anything()).andRespond(withSuccess(confirmacion(evento.idEvento(),"OTRO"),MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class,()->cliente.entregar(evento));
    }
    @Test void respuestaSinConfirmacionEsRechazada() {
        servidor.expect(anything()).andRespond(withNoContent());
        assertThrows(IllegalStateException.class,()->cliente.entregar(evento));
    }
}
