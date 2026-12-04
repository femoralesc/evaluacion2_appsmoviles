package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.repository.RepositorioMovimientos;
import com.example.juntavecinal.finanzas.servicio.*;
import org.junit.jupiter.api.Test;
import java.math.BigInteger;
import java.time.YearMonth;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class PruebasResumenFinanciero {
    @Test void conservaPrecisionYNoIncluyeMovimientosPersonales() {
        var repositorio=mock(RepositorioMovimientos.class);
        var mes=YearMonth.of(2026,12);
        var ingresos=BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO);
        when(repositorio.sumarMes(mes)).thenReturn(new TotalesFinancieros(ingresos,BigInteger.valueOf(500)));
        when(repositorio.agruparMes(mes)).thenReturn(List.of(new TotalCategoria(TipoMovimiento.INGRESO,"Arriendos",ingresos)));
        var resumen=new ServicioConsultasFinancieras(repositorio).resumir(mes,RolUsuario.VECINO);
        assertEquals(ingresos.subtract(BigInteger.valueOf(500)),resumen.saldo());
        assertEquals(ingresos,resumen.ingresosPorCategoria().get("Arriendos"));
        assertFalse(resumen.puedeVerDetalle());
        assertFalse(resumen.puedeRegistrar());
        verify(repositorio,never()).listarMes(any(),anyInt(),anyInt());
    }
    @Test void huellaNormalizaBordesPeroDistingueMontoYOperacion() {
        var generador=new GeneradorHuellas(new tools.jackson.databind.ObjectMapper());
        String base=generador.movimiento(new SolicitudMovimiento("Agua","Servicios",1000L,TipoMovimiento.GASTO));
        assertEquals(base,generador.movimiento(new SolicitudMovimiento(" Agua "," Servicios ",1000L,TipoMovimiento.GASTO)));
        assertNotEquals(base,generador.movimiento(new SolicitudMovimiento("Agua","Servicios",2000L,TipoMovimiento.GASTO)));
        assertNotEquals(base,generador.pago(java.util.UUID.randomUUID(),1000));
        assertEquals(64,base.length());
    }
}
