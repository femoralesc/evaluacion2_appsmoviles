package com.example.juntavecinal.reservas.servicio;
import com.example.juntavecinal.reservas.configuracion.PropiedadesEntregaAvisos;
import com.example.juntavecinal.reservas.repository.*;
import org.slf4j.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.client.RestClientException;

@Service
public class ServicioEntregaAvisos {
    private static final Logger registro=LoggerFactory.getLogger(ServicioEntregaAvisos.class);
    private final RepositorioEntregas repositorio;
    private final ClienteEntregaAvisos cliente;
    private final PropiedadesEntregaAvisos propiedades;
    public ServicioEntregaAvisos(RepositorioEntregas repositorio,ClienteEntregaAvisos cliente,PropiedadesEntregaAvisos propiedades) {
        this.repositorio=repositorio;this.cliente=cliente;this.propiedades=propiedades;
    }
    // Una transacción y un bloqueo por evento. Si el proceso cae, PostgreSQL libera el bloqueo.
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public boolean entregarSiguiente() {
        var pendiente=repositorio.bloquearSiguiente(propiedades.maxIntentos());
        if(pendiente.isEmpty()) return false;
        var evento=pendiente.get();
        try { cliente.entregar(evento); }
        catch(RestClientException | IllegalStateException error) {
            long espera=Math.min((long)propiedades.esperaBaseSegundos()*(1L<<Math.min(evento.intentos(),20)),propiedades.esperaMaximaSegundos());
            repositorio.posponer(evento.idEvento(),espera);
            registro.warn("Entrega de evento {} pendiente tras el intento {}.",evento.idEvento(),evento.intentos()+1);
            return true;
        }
        repositorio.confirmar(evento.idEvento());
        return true;
    }
}
