package com.example.juntavecinal.reservas.servicio;
import com.example.juntavecinal.reservas.configuracion.PropiedadesEntregaAvisos;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix="avisos.entrega",name="habilitada",havingValue="true",matchIfMissing=true)
public class ProgramadorAvisos {
    private static final Logger registro=LoggerFactory.getLogger(ProgramadorAvisos.class);
    private final ServicioEntregaAvisos entregas;
    private final PropiedadesEntregaAvisos propiedades;
    public ProgramadorAvisos(ServicioEntregaAvisos entregas,PropiedadesEntregaAvisos propiedades) { this.entregas=entregas;this.propiedades=propiedades; }
    @Scheduled(initialDelayString="${avisos.entrega.espera-inicial-ms:10000}",fixedDelayString="${avisos.entrega.intervalo-ms:5000}")
    public void entregarPendientes() {
        try {
            for(int indice=0;indice<propiedades.lote() && !Thread.currentThread().isInterrupted();indice++) {
                if(!entregas.entregarSiguiente()) break;
            }
        } catch(RuntimeException error) {
            registro.warn("No se pudo completar el lote de avisos; se volverá a consultar en el próximo ciclo.");
        }
    }
}
