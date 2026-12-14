package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PruebasGestionReservas : BasePruebasRemotas() {
    @Test fun laPropiedadSeCompruebaPorUuidAunqueLosNombresCoincidan() = runTest {
        transporte.reservas=listOf(TransportePrueba.reserva())
        val modelo=modelo();assertTrue(modelo.iniciarSesion("vecino","valida"));advanceUntilIdle()
        val reserva=modelo.estadoAplicacion.value.reservas.single()
        assertTrue(modelo.puedeModificarReserva(reserva))
        assertFalse(modelo.puedeModificarReserva(reserva.copy(idSolicitante=TransportePrueba.DIRECTIVA)))
    }
    @Test fun edicionEnviaLaVersionYLasFechasIso() = runTest {
        acceso.autenticar("vecino","valida");val repositorio=RepositorioJuntaVecinal(acceso)
        val reserva=ConversorRespuestas().reserva(TransportePrueba.reserva())
        repositorio.editarReserva(reserva,"16/01/2027","11:00"," Motivo ")
        val peticion=transporte.peticiones.last()
        assertEquals("PUT",peticion.metodo);assertEquals(7L,peticion.datos!!.get("version").asLong)
        assertEquals("2027-01-16",peticion.datos.get("fecha").asString);assertEquals("Motivo",peticion.datos.get("motivo").asString)
        assertFalse(peticion.datos.has("idSolicitante"))
    }
    @Test fun cancelacionEnviaLaVersionAlServidor() = runTest {
        acceso.autenticar("vecino","valida")
        RepositorioJuntaVecinal(acceso).cancelarReserva(ConversorRespuestas().reserva(TransportePrueba.reserva()))
        val peticion=transporte.peticiones.last()
        assertEquals("PATCH",peticion.metodo);assertTrue(peticion.ruta.endsWith("/cancelacion"));assertEquals(7L,peticion.datos!!.get("version").asLong)
    }
    @Test fun disponibilidadProvieneDelServidorYNoDeLaListaPersonal() = runTest {
        acceso.autenticar("vecino","valida")
        assertEquals(setOf("11:00"),RepositorioJuntaVecinal(acceso).disponibilidad("15/01/2027"))
    }
    @Test fun rechazaFechasInexistentesSinNormalizarlas() {
        try { ConversorRespuestas().fechaServidor("31/02/2027");fail() } catch(_: java.time.DateTimeException) { }
    }
}
