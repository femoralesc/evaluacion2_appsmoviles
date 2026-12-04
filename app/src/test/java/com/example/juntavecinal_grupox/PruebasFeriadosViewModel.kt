package com.example.juntavecinal_grupox

import androidx.lifecycle.ViewModelStore
import com.example.juntavecinal_grupox.repository.RepositorioFeriados
import com.example.juntavecinal_grupox.viewmodel.PrincipalViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PruebasFeriadosViewModel : BasePruebasRemotas() {
    private val api=ApiFeriadosPrueba()
    private val modelos=ViewModelStore()
    private suspend fun prepararModelo()=PrincipalViewModel(acceso,feriados=RepositorioFeriados(api)).also {
        modelos.put("feriados",it);it.iniciarSesion("vecino","valida")
    }
    @After fun limpiarFeriados() { modelos.clear() }
    @Test fun seleccionaElAnioDeLaFechaYEncuentraElFeriado() = runTest {
        val modelo=prepararModelo();advanceUntilIdle();modelo.consultarFeriados("01/01/2027");advanceUntilIdle()
        val estado=modelo.estadoAplicacion.value.estadoFeriados
        assertEquals(listOf(2027),api.consultas);assertTrue(estado.consultados);assertEquals("Año Nuevo",estado.feriados.single().nombre)
    }
    @Test fun cambiarDeDiaEnElMismoAnioRetiraElAvisoAnterior() = runTest {
        val modelo=prepararModelo();advanceUntilIdle();modelo.consultarFeriados("01/01/2027");advanceUntilIdle()
        modelo.consultarFeriados("02/01/2027");advanceUntilIdle()
        assertTrue(modelo.estadoAplicacion.value.estadoFeriados.feriados.isEmpty());assertTrue(modelo.estadoAplicacion.value.estadoFeriados.consultados)
        assertEquals(1,api.consultas.size)
    }
    @Test fun unaFechaInvalidaNoEnviaConsultas() = runTest {
        val modelo=prepararModelo();advanceUntilIdle();modelo.consultarFeriados("31/02/2027");advanceUntilIdle()
        assertNotNull(modelo.estadoAplicacion.value.estadoFeriados.error);assertTrue(api.consultas.isEmpty())
        modelo.consultarFeriados("");assertNull(modelo.estadoAplicacion.value.estadoFeriados.error)
    }
    @Test fun elFalloDeFeriadosSePuedeReintentarYNoBloqueaLaReserva() = runTest {
        val modelo=prepararModelo();advanceUntilIdle();api.responder={throw IOException("sin red")}
        modelo.consultarFeriados("01/01/2027");advanceUntilIdle()
        assertNotNull(modelo.estadoAplicacion.value.estadoFeriados.error);assertFalse(modelo.estadoAplicacion.value.soloConsulta)
        assertTrue(modelo.solicitarReserva("01/01/2027","09:00","Taller de prueba"));advanceUntilIdle()
        api.responder={listOf(ApiFeriadosPrueba.feriado("2027-01-01"))}
        modelo.consultarFeriados("01/01/2027",true);advanceUntilIdle()
        assertNull(modelo.estadoAplicacion.value.estadoFeriados.error);assertEquals(1,modelo.estadoAplicacion.value.estadoFeriados.feriados.size)
    }
    @Test fun unaRespuestaLentaNoReemplazaLaFechaMasReciente() = runTest {
        val modelo=prepararModelo();advanceUntilIdle();val espera=CompletableDeferred<Unit>()
        api.responder={anio->if(anio==2026) withContext(NonCancellable) { espera.await() };listOf(ApiFeriadosPrueba.feriado("$anio-01-01"))}
        modelo.consultarFeriados("01/01/2026");runCurrent()
        modelo.consultarFeriados("01/01/2027");runCurrent()
        assertEquals("01/01/2027",modelo.estadoAplicacion.value.estadoFeriados.fecha)
        espera.complete(Unit);advanceUntilIdle()
        assertEquals(2027,modelo.estadoAplicacion.value.estadoFeriados.feriados.single().fecha.year)
    }
    @Test fun cerrarSesionImpideQueUnaRespuestaTardiaRepuebleLaPantalla() = runTest {
        val modelo=prepararModelo();advanceUntilIdle();val espera=CompletableDeferred<Unit>()
        api.responder={withContext(NonCancellable) { espera.await() };listOf(ApiFeriadosPrueba.feriado("2027-01-01"))}
        modelo.consultarFeriados("01/01/2027");runCurrent();modelo.cerrarSesion();runCurrent()
        espera.complete(Unit);advanceUntilIdle()
        assertNull(modelo.estadoAplicacion.value.usuarioActual);assertTrue(modelo.estadoAplicacion.value.estadoFeriados.feriados.isEmpty())
        assertFalse(modelo.estadoAplicacion.value.estadoFeriados.consultando)
    }
}
