package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.repository.RepositorioAvisos
import com.example.juntavecinal_grupox.repository.ConversorRespuestas
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PruebasAvisos : BasePruebasRemotas() {
    @Test fun muestraLaMismaHoraParaUtcYUnaFechaConDesfase() {
        val utc=TransportePrueba.aviso(1).apply { addProperty("creadoEn","2026-12-04T03:50:00Z") }
        val desplazada=utc.deepCopy().apply { addProperty("creadoEn","2026-12-04T00:50:00-03:00") }
        val conversor=ConversorRespuestas()
        assertEquals("04/12/2026 00:50",conversor.aviso(utc,TransportePrueba.VECINO).fecha)
        assertEquals(conversor.aviso(utc,TransportePrueba.VECINO).fecha,conversor.aviso(desplazada,TransportePrueba.VECINO).fecha)
    }
    @Test fun cuentaTodosLosNoLeidosYPermiteCargarMasPaginas() = runTest {
        transporte.avisos=(1..25).map(TransportePrueba::aviso);transporte.noLeidos=25
        val modelo=modelo();modelo.iniciarSesion("vecino","valida");advanceUntilIdle()
        assertEquals(20,modelo.estadoAplicacion.value.avisos.size);assertEquals(25L,modelo.estadoAplicacion.value.avisosSinLeer)
        modelo.cargarMasAvisos();advanceUntilIdle()
        assertEquals(25,modelo.estadoAplicacion.value.avisos.size)
        assertEquals(25,modelo.estadoAplicacion.value.avisos.map { it.id }.distinct().size)
    }
    @Test fun lecturaUtilizaLaRutaAutenticadaYSinElegirDestinatarios() = runTest {
        acceso.autenticar("vecino","valida");RepositorioAvisos(acceso).marcarLeido("00000000-0000-0000-0001-000000000001")
        val peticion=transporte.peticiones.last()
        assertEquals("PATCH",peticion.metodo);assertTrue(peticion.ruta.endsWith("/lectura"))
        assertEquals("token-inicial",peticion.token);assertNull(peticion.datos)
    }
    @Test fun noGeneraAvisosLocalesAlRechazarUnaOperacion() = runTest {
        val modelo=modelo();modelo.iniciarSesion("vecino","valida");advanceUntilIdle()
        assertFalse(modelo.registrarPago(TransportePrueba.RESERVA,15000))
        assertTrue(modelo.estadoAplicacion.value.avisos.isEmpty())
    }
}
