package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.ui.navegacion.RutasAplicacion
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigInteger

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PruebasAccesoPorPerfil : BasePruebasRemotas() {
    @Test fun noPermiteNavegarNiEnviarOperacionesSinSesion() = runTest {
        val modelo=modelo()
        assertFalse(modelo.puedeAcceder(RutasAplicacion.Inicio));assertFalse(modelo.solicitarReserva("15/01/2027","09:00","Taller"))
        assertFalse(modelo.registrarPago(TransportePrueba.RESERVA,1000));assertTrue(transporte.peticiones.isEmpty())
    }
    @Test fun vecinoConsultaTotalesExactosSinDescargarDetalleFinanciero() = runTest {
        val modelo=modelo();modelo.iniciarSesion("vecino","valida");advanceUntilIdle()
        assertEquals(BigInteger("9223372036854775808"),modelo.estadoAplicacion.value.totalIngresos)
        assertFalse(modelo.obtenerResumenFinanciero(modelo.estadoAplicacion.value).puedeVerDetalle)
        assertFalse(transporte.peticiones.any { it.ruta.startsWith("/api/v1/movimientos?") })
        assertFalse(modelo.registrarMovimiento("Agua","Servicios",1000,TipoMovimiento.GASTO))
    }
    @Test fun directivaNoPuedeRegistrarMovimientos() = runTest {
        transporte.rol=RolUsuario.DIRECTIVA
        val modelo=modelo();modelo.iniciarSesion("directiva","valida");advanceUntilIdle()
        assertFalse(modelo.puedeAcceder(RutasAplicacion.FormularioMovimiento))
        assertFalse(modelo.registrarMovimiento("Agua","Servicios",1000,TipoMovimiento.GASTO))
        assertFalse(transporte.peticiones.any { it.metodo=="POST" && it.ruta=="/api/v1/movimientos" })
    }
    @Test fun cerrarSesionBorraElDetalleYLosAvisos() = runTest {
        transporte.rol=RolUsuario.TESORERIA
        val modelo=modelo();modelo.iniciarSesion("tesoreria","valida");advanceUntilIdle();modelo.cerrarSesion();advanceUntilIdle()
        val estado=modelo.estadoAplicacion.value
        assertNull(estado.usuarioActual);assertNull(estado.resumen);assertTrue(estado.reservas.isEmpty());assertTrue(estado.avisos.isEmpty())
    }
}
