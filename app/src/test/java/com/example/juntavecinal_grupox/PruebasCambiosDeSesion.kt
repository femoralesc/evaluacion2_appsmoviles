package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PruebasCambiosDeSesion : BasePruebasRemotas() {
    @Test fun respuestaDeUnaSesionCerradaNoSeEntregaALaSiguiente() = runTest {
        acceso.autenticar("vecino","valida")
        val espera=CompletableDeferred<Unit>()
        transporte.respuestaAdicional={ peticion->if(peticion.ruta=="/api/v1/reservas?pagina=0") { espera.await();TransportePrueba.json("{\"elementos\":[]}") } else null }
        val consulta=async { try { acceso.solicitar(ServicioBackend.RESERVAS,"GET","/api/v1/reservas?pagina=0");false } catch(_: CancellationException) { true } }
        runCurrent();assertFalse(consulta.isCompleted)
        acceso.cerrarSesion();transporte.rol=RolUsuario.DIRECTIVA;acceso.autenticar("directiva","valida")
        espera.complete(Unit);assertTrue(consulta.await())
        assertEquals(RolUsuario.DIRECTIVA,acceso.usuarioActual()!!.rol)
    }
    @Test fun actualizarElPerfilRetiraElDetalleSiElRolCambio() = runTest {
        transporte.rol=RolUsuario.TESORERIA
        val modelo=modelo();modelo.iniciarSesion("tesoreria","valida");advanceUntilIdle()
        val consultasAntes=transporte.peticiones.count { it.ruta.startsWith("/api/v1/movimientos?") }
        transporte.respuestaAdicional={ peticion->if(peticion.ruta=="/api/v1/usuarios/actual") transporte.sesion().getAsJsonObject("perfil").apply { addProperty("rol","VECINO") } else null }
        modelo.actualizarDatos();advanceUntilIdle()
        assertEquals(RolUsuario.VECINO,modelo.estadoAplicacion.value.perfilActivo)
        assertFalse(modelo.estadoAplicacion.value.resumen!!.puedeVerDetalle)
        assertTrue(modelo.estadoAplicacion.value.movimientos.isEmpty())
        assertEquals(consultasAntes,transporte.peticiones.count { it.ruta.startsWith("/api/v1/movimientos?") })
    }
    @Test fun perfilInactivoCierraLaSesionYDescartaLosDatos() = runTest {
        val modelo=modelo();modelo.iniciarSesion("vecino","valida");advanceUntilIdle()
        transporte.respuestaAdicional={ peticion->if(peticion.ruta=="/api/v1/usuarios/actual") throw FalloApi(403,"PERFIL_INACTIVO","Perfil inactivo");null }
        modelo.actualizarDatos();advanceUntilIdle()
        assertNull(modelo.estadoAplicacion.value.usuarioActual);assertNull(acceso.usuarioActual())
        assertTrue(modelo.estadoAplicacion.value.reservas.isEmpty())
    }
    @Test fun unCambioDeRolNoConservaReservasAnterioresSiLaRecargaFalla() = runTest {
        transporte.rol=RolUsuario.DIRECTIVA
        transporte.reservas=listOf(TransportePrueba.reserva())
        val modelo=modelo();modelo.iniciarSesion("directiva","valida");advanceUntilIdle()
        assertEquals(1,modelo.estadoAplicacion.value.reservas.size)
        transporte.respuestaAdicional={ peticion->
            if(peticion.ruta=="/api/v1/usuarios/actual") transporte.sesion().getAsJsonObject("perfil").apply { addProperty("rol","VECINO") }
            else if(peticion.ruta.startsWith("/api/v1/reservas?")) throw FalloApi(0,"SIN_CONEXION","No hay conexión")
            else null
        }
        modelo.actualizarDatos();advanceUntilIdle()
        assertEquals(RolUsuario.VECINO,modelo.estadoAplicacion.value.perfilActivo)
        assertTrue(modelo.estadoAplicacion.value.reservas.isEmpty())
        assertFalse(modelo.estadoAplicacion.value.reservasConsultadas)
    }
    @Test fun reintentarLaMismaFechaNoRecibeElEstadoDeLaConsultaCancelada() = runTest {
        val modelo=modelo();modelo.iniciarSesion("vecino","valida");advanceUntilIdle()
        val primera=CompletableDeferred<Unit>();val segunda=CompletableDeferred<Unit>();var llamadas=0
        transporte.respuestaAdicional={ peticion->if(peticion.ruta.startsWith("/api/v1/disponibilidad")) {
            if(llamadas++==0) primera.await() else segunda.await()
            TransportePrueba.json("{\"bloques\":[{\"hora\":\"11:00\",\"disponible\":true}]}")
        } else null }
        modelo.consultarDisponibilidad("15/01/2027");runCurrent()
        modelo.consultarDisponibilidad("15/01/2027");runCurrent()
        assertTrue(modelo.estadoAplicacion.value.consultandoDisponibilidad)
        segunda.complete(Unit);advanceUntilIdle()
        assertFalse(modelo.estadoAplicacion.value.consultandoDisponibilidad)
        assertEquals(setOf("11:00"),modelo.estadoAplicacion.value.horariosDisponibles)
    }
}
