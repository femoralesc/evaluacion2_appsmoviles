package com.example.juntavecinal_grupox

import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import com.example.juntavecinal_grupox.ui.navegacion.RutasAplicacion
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PruebasRegistroVecinos : BasePruebasRemotas() {
    @Test fun registroPublicoNoGuardaSesionNiEnviaTokensYNormalizaLosDatos() = runTest {
        transporte.respuestaAdicional={ peticion -> if(peticion.ruta=="/api/v1/registros")
            TransportePrueba.json("""{"estado":"PENDIENTE","mensaje":"Pendiente de Directiva.","nombreUsuario":"persona"}""") else null }
        val modelo=modelo()
        assertTrue(modelo.registrarVecino(" Persona "," PERSONA "," PERSONA@EXAMPLE.COM ","clave-larga-prueba"))
        val peticion=transporte.peticiones.single()
        assertNull(peticion.token)
        assertEquals("persona",peticion.datos!!.get("nombreUsuario").asString)
        assertEquals("persona@example.com",peticion.datos.get("correo").asString)
        assertFalse(peticion.datos.has("rol"))
        assertNull(acceso.usuarioActual())
        assertNull(modelo.estadoAplicacion.value.usuarioActual)
        assertEquals(EstadoRegistro.PENDIENTE,modelo.estadoAplicacion.value.resultadoRegistro!!.estado)
    }
    @Test fun formularioInvalidoNoLlamaAlBackend() = runTest {
        val modelo=modelo()
        assertFalse(modelo.registrarVecino("","x","sin-correo","corta"))
        assertTrue(transporte.peticiones.isEmpty())
        assertNotNull(modelo.estadoAplicacion.value.errorRegistro)
    }
    @Test fun errorDeRedPermiteRetomarRegistroSinCrearSesion() = runTest {
        transporte.respuestaAdicional={ peticion -> if(peticion.ruta=="/api/v1/registros") throw FalloApi(0,"RESULTADO_DESCONOCIDO","No se pudo confirmar."); null }
        val modelo=modelo()
        assertFalse(modelo.registrarVecino("Persona","persona","persona@example.com","clave-larga-prueba"))
        assertFalse(modelo.estadoAplicacion.value.cargando)
        assertNull(acceso.usuarioActual())
    }
    @Test fun vecinoYTesoreriaNoPuedenNavegarARevisionNiEnviarDecisiones() = runTest {
        for(rol in listOf(RolUsuario.VECINO,RolUsuario.TESORERIA)) {
            transporte.rol=rol
            val modelo=modelo(); modelo.iniciarSesion(rol.name.lowercase(),"valida"); advanceUntilIdle()
            assertFalse(modelo.puedeAcceder(RutasAplicacion.RegistrosVecinos))
            modelo.actualizarRegistros(); advanceUntilIdle()
            assertFalse(modelo.decidirRegistro(TransportePrueba.VECINO,EstadoRegistro.APROBADA,""))
        }
        assertFalse(transporte.peticiones.any { it.ruta.startsWith("/api/v1/registros") })
    }
    @Test fun directivaEnviaVersionDeLaSolicitudYActualizaLaLista() = runTest {
        transporte.rol=RolUsuario.DIRECTIVA
        var aprobada=false
        transporte.respuestaAdicional={ peticion -> when {
            peticion.ruta.startsWith("/api/v1/registros?") -> TransportePrueba.json(
                if(aprobada) """{"elementos":[],"pagina":0,"hayMas":false}"""
                else """{"elementos":[{"idUsuario":"${TransportePrueba.VECINO}","nombreUsuario":"persona","nombre":"Persona","correo":"persona@example.com","creadoEn":"2026-12-14T12:00:00Z","version":3}],"pagina":0,"hayMas":false}""")
            peticion.ruta.endsWith("/decision") -> { aprobada=true; TransportePrueba.json("{}") }
            else -> null
        } }
        val modelo=modelo(); modelo.iniciarSesion("directiva","valida"); advanceUntilIdle()
        modelo.actualizarRegistros(); advanceUntilIdle()
        assertTrue(modelo.puedeAcceder(RutasAplicacion.RegistrosVecinos))
        assertTrue(modelo.decidirRegistro(TransportePrueba.VECINO,EstadoRegistro.APROBADA,"")); advanceUntilIdle()
        val decision=transporte.peticiones.single { it.ruta.endsWith("/decision") }
        assertEquals(3L,decision.datos!!.get("version").asLong)
        assertEquals("APROBADA",decision.datos.get("estado").asString)
        assertTrue(modelo.estadoAplicacion.value.registrosVecinos.isEmpty())
        modelo.cerrarSesion(); advanceUntilIdle()
        assertFalse(modelo.estadoAplicacion.value.registrosConsultados)
    }
    @Test fun solicitudesDeRegistroNoSeIncluyenEnLaCacheSinConexion() {
        assertFalse(PoliticaCache().permiteRecurso("USUARIOS|/api/v1/registros?pagina=0"))
    }
}
