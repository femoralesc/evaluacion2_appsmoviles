package com.example.juntavecinal.reservas.repository;
import com.example.juntavecinal.reservas.model.*;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.RestClient;
import java.util.Map;

@Repository
public class ClienteEntregaAvisos {
    private final RestClient cliente;
    public ClienteEntregaAvisos(RestClient transporteUsuarios) { this.cliente=transporteUsuarios; }
    public void entregar(EventoPendiente evento) {
        var respuesta=cliente.post().uri("/interno/v1/avisos")
            .body(Map.of("idEvento",evento.idEvento(),"tipoEvento",evento.tipo(),"datos",evento.datos()))
            .retrieve().toEntity(ConfirmacionEvento.class);
        var confirmacion=respuesta.getBody();
        if((respuesta.getStatusCode().value()!=200 && respuesta.getStatusCode().value()!=201)
            || confirmacion==null || !evento.idEvento().equals(confirmacion.idEvento())
            || !"RESERVAS".equals(confirmacion.origen())) {
            throw new IllegalStateException("Usuarios no confirmó el evento enviado.");
        }
    }
}
