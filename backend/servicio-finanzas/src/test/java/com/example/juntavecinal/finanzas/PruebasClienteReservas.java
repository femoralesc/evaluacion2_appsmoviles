package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.repository.ClienteReservas;
import com.example.juntavecinal.finanzas.servicio.FalloServicio;
import com.example.juntavecinal.finanzas.model.EstadoReserva;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
class PruebasClienteReservas {
    private MockRestServiceServer servidor;
    private ClienteReservas cliente;
    private final UUID id=UUID.randomUUID();
    @BeforeEach void preparar() {
        var constructor=RestClient.builder().baseUrl("https://reservas.example.invalid").defaultHeader("X-Clave-Servicio","prueba");
        servidor=MockRestServiceServer.bindTo(constructor).build();
        cliente=new ClienteReservas(constructor.build());
    }
    @Test void consultaReservaConClaveInternaYAceptaCamposAdicionales() {
        String cuerpo="{\"id\":\""+id+"\",\"idSolicitante\":\""+UUID.randomUUID()+"\",\"motivo\":\"Taller\",\"fecha\":\"2026-12-10\",\"hora\":\"09:00\",\"estado\":\"APROBADA\",\"version\":1}";
        servidor.expect(requestTo("https://reservas.example.invalid/interno/v1/reservas/"+id)).andExpect(header("X-Clave-Servicio","prueba"))
            .andRespond(withSuccess(cuerpo,MediaType.APPLICATION_JSON));
        assertEquals(EstadoReserva.APROBADA,cliente.obtenerReserva(id).estado());
        servidor.verify();
    }
    @Test void reservaAusenteProduce404() {
        servidor.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(FalloServicio.class,()->cliente.obtenerReserva(id)).obtenerEstado());
    }
    @Test void caidaDelServicioNoSeConvierteEnReservaValida() {
        servidor.expect(anything()).andRespond(withServerError());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(FalloServicio.class,()->cliente.obtenerReserva(id)).obtenerEstado());
    }
    @Test void respuestaIncompletaEsRechazada() {
        servidor.expect(anything()).andRespond(withSuccess("{}",MediaType.APPLICATION_JSON));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(FalloServicio.class,()->cliente.obtenerReserva(id)).obtenerEstado());
    }
}
