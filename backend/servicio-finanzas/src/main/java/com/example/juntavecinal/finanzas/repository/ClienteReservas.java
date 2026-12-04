package com.example.juntavecinal.finanzas.repository;
import com.example.juntavecinal.finanzas.model.ReservaRemota;
import com.example.juntavecinal.finanzas.servicio.FalloServicio;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.*;
import java.util.UUID;
@Repository
public class ClienteReservas implements RepositorioReservas {
    private final RestClient cliente;
    public ClienteReservas(RestClient transporteReservas) { this.cliente=transporteReservas; }
    @Override public ReservaRemota obtenerReserva(UUID id) {
        try {
            var reserva=cliente.get().uri("/interno/v1/reservas/{id}",id).retrieve().body(ReservaRemota.class);
            if(reserva==null || !id.equals(reserva.id()) || reserva.idSolicitante()==null || reserva.estado()==null
                || reserva.motivo()==null || reserva.motivo().isBlank() || reserva.fecha()==null || reserva.hora()==null) {
                throw FalloServicio.dependenciaNoDisponible();
            }
            return reserva;
        } catch(RestClientResponseException error) {
            if(error.getStatusCode().value()==404) throw new FalloServicio(HttpStatus.NOT_FOUND,"RESERVA_NO_ENCONTRADA","No se encontró la reserva.");
            throw FalloServicio.dependenciaNoDisponible();
        } catch(RestClientException error) { throw FalloServicio.dependenciaNoDisponible(); }
    }
}
