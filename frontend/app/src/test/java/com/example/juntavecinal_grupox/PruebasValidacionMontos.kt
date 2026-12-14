package com.example.juntavecinal_grupox

import com.example.juntavecinal_grupox.model.TipoMovimiento
import com.example.juntavecinal_grupox.model.Monto
import com.example.juntavecinal_grupox.viewmodel.PrincipalViewModel
import org.junit.Assert.*
import org.junit.Test

class PruebasValidacionMontos {
    @Test
    fun aceptaPesosEnterosConOSinSeparadorDeMiles() {
        assertEquals(15000L, Monto.desdeTexto("15000")?.valorEnPesos)
        assertEquals(15000L, Monto.desdeTexto("15.000")?.valorEnPesos)
        assertEquals(1500000L, Monto.desdeTexto("1.500.000")?.valorEnPesos)
        assertEquals(15000L, Monto.desdeTexto(" 15.000 ")?.valorEnPesos)
    }

    @Test
    fun rechazaVaciosCeroDecimalesYSeparadoresIncorrectos() {
        for (texto in listOf("", " ", "0", "000", "-15000", "15..000", "15.00", "15,50", "abc", "15 000")) {
            assertNull(texto, Monto.desdeTexto(texto))
        }
    }

    @Test
    fun rechazaMontosFueraDelRangoAdmitido() {
        assertNull(Monto.desdeTexto("99999999999999999999"))
        assertNull(Monto.desdeTexto("99.999.999.999.999.999.999"))
    }

    @Test
    fun aceptaLosLimitesDePesosPositivos() {
        assertEquals(1L, Monto.desdeTexto("1")?.valorEnPesos)
        assertEquals(Long.MAX_VALUE, Monto.desdeTexto("9.223.372.036.854.775.807")?.valorEnPesos)
        assertNull(Monto.desdeTexto("9.223.372.036.854.775.808"))
    }

}
