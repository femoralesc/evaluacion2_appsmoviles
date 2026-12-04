package com.example.juntavecinal.reservas;
import com.example.juntavecinal.reservas.repository.ClienteUsuarios;
import com.example.juntavecinal.reservas.servicio.FalloServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
class PruebasClienteUsuarios {
    private MockRestServiceServer servidor;
    private ClienteUsuarios cliente;
    private final UUID id = UUID.randomUUID();
    @BeforeEach void preparar() {
        var constructor = RestClient.builder().baseUrl("https://usuarios.example.invalid").defaultHeader("X-Clave-Servicio", "clave-prueba");
        servidor = MockRestServiceServer.bindTo(constructor).build();
        cliente = new ClienteUsuarios(constructor.build());
    }
    private String perfil(boolean activo, UUID identidad) {
        return "{\"idUsuario\":\"" + identidad + "\",\"nombre\":\"Vecino\",\"rol\":\"VECINO\",\"activo\":" + activo + "}";
    }
    @Test void consultaAlOtroMicroservicioConClaveInterna() {
        servidor.expect(requestTo("https://usuarios.example.invalid/interno/v1/usuarios/" + id + "/autorizacion"))
            .andExpect(header("X-Clave-Servicio","clave-prueba")).andRespond(withSuccess(perfil(true,id),MediaType.APPLICATION_JSON));
        assertEquals(id,cliente.obtenerAutorizacion(id).idUsuario());
        servidor.verify();
    }
    @Test void rechazaPerfilInactivo() {
        servidor.expect(anything()).andRespond(withSuccess(perfil(false,id),MediaType.APPLICATION_JSON));
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(FalloServicio.class,()->cliente.obtenerAutorizacion(id)).obtenerEstado());
    }
    @Test void rechazaRespuestaConIdentidadDiferente() {
        servidor.expect(anything()).andRespond(withSuccess(perfil(true,UUID.randomUUID()),MediaType.APPLICATION_JSON));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(FalloServicio.class,()->cliente.obtenerAutorizacion(id)).obtenerEstado());
    }
    @Test void falloDeClaveInternaNoSeAtribuyeAlUsuario() {
        servidor.expect(anything()).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(FalloServicio.class,()->cliente.obtenerAutorizacion(id)).obtenerEstado());
    }
    @Test void caidaDelServicioProduce503() {
        servidor.expect(anything()).andRespond(withServerError());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(FalloServicio.class,()->cliente.obtenerAutorizacion(id)).obtenerEstado());
    }
}
