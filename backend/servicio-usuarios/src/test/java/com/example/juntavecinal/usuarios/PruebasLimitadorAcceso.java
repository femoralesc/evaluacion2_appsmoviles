package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.seguridad.LimitadorAcceso;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PruebasLimitadorAcceso {
    @Test void limitaPorDireccionSinBloquearOtraDireccion() {
        var limitador = new LimitadorAcceso(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        for (int intento = 0; intento < 20; intento++) assertTrue(limitador.permitir("direccion-uno"));
        assertFalse(limitador.permitir("direccion-uno"));
        assertTrue(limitador.permitir("direccion-dos"));
    }
    @Test void permiteNuevosIntentosAlPasarUnMinuto() {
        var reloj = mock(Clock.class);
        when(reloj.instant()).thenReturn(Instant.EPOCH);
        var limitador = new LimitadorAcceso(reloj);
        for (int intento = 0; intento < 20; intento++) limitador.permitir("direccion");
        assertFalse(limitador.permitir("direccion"));
        when(reloj.instant()).thenReturn(Instant.EPOCH.plusSeconds(60));
        assertTrue(limitador.permitir("direccion"));
    }
}
