package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.configuracion.PropiedadesEntregaAvisos;
import com.example.juntavecinal.finanzas.model.EventoPendiente;
import com.example.juntavecinal.finanzas.repository.*;
import com.example.juntavecinal.finanzas.servicio.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PruebasEntregaAvisos {
    private final RepositorioEntregas repositorio=mock(RepositorioEntregas.class);
    private final ClienteEntregaAvisos cliente=mock(ClienteEntregaAvisos.class);
    private final PropiedadesEntregaAvisos propiedades=new PropiedadesEntregaAvisos(8,2,5,300);
    private final ServicioEntregaAvisos servicio=new ServicioEntregaAvisos(repositorio,cliente,propiedades);
    private EventoPendiente evento(int intentos) { return new EventoPendiente(UUID.randomUUID(),"MOVIMIENTO_REGISTRADO",new ObjectMapper().createObjectNode(),intentos); }
    @Test void sinPendientesNoLlamaAUsuarios() {
        when(repositorio.bloquearSiguiente(8)).thenReturn(Optional.empty());
        assertFalse(servicio.entregarSiguiente());verifyNoInteractions(cliente);
    }
    @Test void soloConfirmaDespuesDeLaEntrega() {
        var evento=evento(0);when(repositorio.bloquearSiguiente(8)).thenReturn(Optional.of(evento));
        assertTrue(servicio.entregarSiguiente());
        var orden=inOrder(cliente,repositorio);orden.verify(cliente).entregar(evento);orden.verify(repositorio).confirmar(evento.idEvento());
        verify(repositorio,never()).posponer(any(),anyLong());
    }
    @Test void falloRemotoConservaElEventoYProgramaReintento() {
        var evento=evento(0);when(repositorio.bloquearSiguiente(8)).thenReturn(Optional.of(evento));
        doThrow(new RestClientException("Indisponible")).when(cliente).entregar(evento);
        assertTrue(servicio.entregarSiguiente());verify(repositorio).posponer(evento.idEvento(),5);
        verify(repositorio,never()).confirmar(any());
    }
    @Test void laEsperaCrecePeroTieneUnLimite() {
        var evento=evento(7);when(repositorio.bloquearSiguiente(8)).thenReturn(Optional.of(evento));
        doThrow(new RestClientException("Indisponible")).when(cliente).entregar(evento);
        servicio.entregarSiguiente();verify(repositorio).posponer(evento.idEvento(),300);
    }
    @Test void confirmacionInvalidaNoMarcaLaEntrega() {
        var evento=evento(1);when(repositorio.bloquearSiguiente(8)).thenReturn(Optional.of(evento));
        doThrow(new IllegalStateException("Confirmación inválida")).when(cliente).entregar(evento);
        servicio.entregarSiguiente();verify(repositorio).posponer(evento.idEvento(),10);verify(repositorio,never()).confirmar(any());
    }
    @Test void elProgramadorRespetaElTamanoDelLote() {
        var entregas=mock(ServicioEntregaAvisos.class);when(entregas.entregarSiguiente()).thenReturn(true);
        new ProgramadorAvisos(entregas,propiedades).entregarPendientes();verify(entregas,times(2)).entregarSiguiente();
    }
    @Test void elProgramadorTerminaCuandoNoHayEventos() {
        var entregas=mock(ServicioEntregaAvisos.class);when(entregas.entregarSiguiente()).thenReturn(false);
        new ProgramadorAvisos(entregas,propiedades).entregarPendientes();verify(entregas).entregarSiguiente();
    }
}
