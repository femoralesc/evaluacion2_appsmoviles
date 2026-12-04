package com.example.juntavecinal_grupox

import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PruebasCacheLocal : BasePruebasRemotas() {
    private val almacen=AlmacenamientoPrueba()
    private var ahora=1800000000000L
    private fun accesoLocal(entorno: String="prueba")=RepositorioAcceso(transporte,almacen,entorno) { ahora }
    private fun desconectar() { transporte.respuestaAdicional={throw FalloApi(0,"SIN_CONEXION","No hay conexión") } }
    private suspend fun autenticarYGuardar(): RepositorioAcceso {
        val acceso=accesoLocal();acceso.autenticar("vecino","valida")
        transporte.reservas=listOf(TransportePrueba.reserva())
        RepositorioJuntaVecinal(acceso).reservas()
        return acceso
    }
    @Test fun restauraLaSesionYLosDatosSinGuardarLaContrasena() = runTest {
        autenticarYGuardar();desconectar()
        val nuevo=accesoLocal();assertEquals(TransportePrueba.VECINO,nuevo.restaurarSesion()!!.id)
        assertEquals(1,RepositorioJuntaVecinal(nuevo).reservas().elementos.size)
        assertTrue(nuevo.estadoCache.value.soloConsulta);assertEquals(ahora,nuevo.estadoCache.value.fechaGuardada)
        assertFalse(almacen.sesion.toString().contains("valida"))
    }
    @Test fun unaCuentaNuevaNoPuedeLeerLaCopiaAnterior() = runTest {
        val anterior=autenticarYGuardar()
        anterior.cerrarSesion();transporte.rol=RolUsuario.DIRECTIVA
        val nueva=accesoLocal();nueva.autenticar("directiva","valida");desconectar()
        try { RepositorioJuntaVecinal(nueva).reservas();fail() } catch(error: FalloApi) { assertEquals("SIN_DATOS_GUARDADOS",error.codigo) }
        assertTrue(almacen.entradas.isEmpty())
    }
    @Test fun unCambioDeServidorDescartaLaSesionYLaCache() = runTest {
        autenticarYGuardar();assertNull(accesoLocal("otro-servidor").restaurarSesion());assertTrue(almacen.entradas.isEmpty())
    }
    @Test fun cerrarSinConexionBorraTodosLosDatosLocales() = runTest {
        val acceso=autenticarYGuardar();desconectar()
        assertFalse(acceso.cerrarSesion());assertNull(almacen.sesion);assertTrue(almacen.entradas.isEmpty());assertTrue(almacen.reintentos.isEmpty())
    }
    @Test fun unaSesionConMasDe24HorasNoAbreDatosSinValidacion() = runTest {
        autenticarYGuardar();ahora+=PoliticaCache().duracionMaxima+1;desconectar()
        try { accesoLocal().restaurarSesion();fail() } catch(error: FalloApi) { assertEquals(401,error.estado) }
        assertNull(almacen.sesion);assertTrue(almacen.entradas.isEmpty())
    }
    @Test fun unaSesionAntiguaSePuedeRevalidarConConexion() = runTest {
        autenticarYGuardar();ahora+=PoliticaCache().duracionMaxima+1
        val nuevo=accesoLocal();assertNotNull(nuevo.restaurarSesion());assertFalse(nuevo.estadoCache.value.soloConsulta)
        assertEquals(ahora,almacen.sesion!!.validadaEn)
    }
    @Test fun unRelojAtrasadoNoAmpliaElAccesoSinConexion() = runTest {
        autenticarYGuardar();ahora-=1000;desconectar()
        try { accesoLocal().restaurarSesion();fail() } catch(error: FalloApi) { assertEquals(401,error.estado) }
    }
    @Test fun erroresDePermisoNoUtilizanLaCache() = runTest {
        val acceso=autenticarYGuardar()
        transporte.respuestaAdicional={throw FalloApi(403,"ACCESO_DENEGADO","No autorizado")}
        try { RepositorioJuntaVecinal(acceso).reservas();fail() } catch(error: FalloApi) { assertEquals(403,error.estado) }
        assertTrue(acceso.estadoCache.value.recursosGuardados.isEmpty())
    }
    @Test fun perfilInactivoBorraTambienLaCopiaPersistida() = runTest {
        val acceso=autenticarYGuardar()
        transporte.respuestaAdicional={throw FalloApi(403,"PERFIL_INACTIVO","Perfil inactivo")}
        try { acceso.actualizarPerfil();fail() } catch(error: FalloApi) { assertEquals(403,error.estado) }
        assertNull(almacen.sesion);assertTrue(almacen.entradas.isEmpty())
    }
    @Test fun lasEscriturasNoSeEnvianCuandoSeUsaLaCopiaLocal() = runTest {
        autenticarYGuardar();desconectar();val nuevo=accesoLocal();nuevo.restaurarSesion()
        val antes=transporte.peticiones.size
        try { RepositorioJuntaVecinal(nuevo).solicitarReserva("15/01/2027","09:00","Taller");fail() }
        catch(error: FalloApi) { assertEquals("SOLO_CONSULTA",error.codigo) }
        assertEquals(antes,transporte.peticiones.size)
    }
    @Test fun actualizarConConexionReemplazaLaCopiaYPermiteCambios() = runTest {
        val acceso=autenticarYGuardar();desconectar();RepositorioJuntaVecinal(acceso).reservas()
        assertTrue(acceso.estadoCache.value.soloConsulta)
        transporte.respuestaAdicional=null;transporte.reservas=emptyList();acceso.comenzarActualizacion();acceso.actualizarPerfil()
        assertTrue(RepositorioJuntaVecinal(acceso).reservas().elementos.isEmpty());assertFalse(acceso.estadoCache.value.soloConsulta)
        assertEquals(0,com.google.gson.JsonParser.parseString(almacen.entradas.values.single().contenido).asJsonObject.getAsJsonArray("elementos").size())
    }
    @Test fun unaEscrituraConfirmadaInvalidaLasPaginasGuardadas() = runTest {
        val acceso=autenticarYGuardar();RepositorioJuntaVecinal(acceso).solicitarReserva("15/01/2027","09:00","Taller")
        assertTrue(almacen.entradas.isEmpty())
    }
    @Test fun laDisponibilidadNuncaSeRecuperaDesdeLaCache() = runTest {
        val acceso=autenticarYGuardar();RepositorioJuntaVecinal(acceso).disponibilidad("15/01/2027");desconectar()
        try { RepositorioJuntaVecinal(acceso).disponibilidad("15/01/2027");fail() } catch(error: FalloApi) { assertEquals("SIN_CONEXION",error.codigo) }
        assertTrue(almacen.entradas.keys.none { it.recurso.contains("disponibilidad") })
    }
    @Test fun elModoConsultaSeRestauraEnUnViewModelNuevo() = runTest {
        val acceso=autenticarYGuardar();RepositorioAvisos(acceso).obtenerAvisos()
        RepositorioJuntaVecinal(acceso).resumen(java.time.YearMonth.now(java.time.ZoneId.of("America/Santiago")),RolUsuario.VECINO)
        desconectar()
        val modelo=com.example.juntavecinal_grupox.viewmodel.PrincipalViewModel(accesoLocal())
        val modelos=androidx.lifecycle.ViewModelStore();modelos.put("persistido",modelo)
        try {
            advanceUntilIdle();assertTrue(modelo.estadoAplicacion.value.soloConsulta);assertEquals(1,modelo.estadoAplicacion.value.reservas.size)
            assertTrue(modelo.estadoAplicacion.value.reservasConsultadas)
            assertFalse(modelo.registrarPago(TransportePrueba.RESERVA,1000))
        } finally { modelos.clear() }
    }
    @Test fun losReintentosFinancierosConservanLaClaveTrasReiniciar() = runTest {
        transporte.rol=RolUsuario.TESORERIA
        val acceso=accesoLocal();acceso.autenticar("tesoreria","valida")
        var primera=true
        transporte.respuestaAdicional={ peticion->if(peticion.ruta=="/api/v1/movimientos" && primera) { primera=false;throw FalloApi(0,"SIN_CONEXION","Resultado incierto") };null }
        try { RepositorioJuntaVecinal(acceso).registrarMovimiento("Agua","Servicios",1000,TipoMovimiento.GASTO);fail() } catch(_: FalloApi) { }
        val clave=transporte.peticiones.last().clave
        val nuevo=accesoLocal();nuevo.restaurarSesion()
        RepositorioJuntaVecinal(nuevo).registrarMovimiento("Agua","Servicios",1000,TipoMovimiento.GASTO)
        assertEquals(clave,transporte.peticiones.last().clave);assertTrue(almacen.reintentos.isEmpty())
    }
    @Test fun sinEspacioParaLaClaveNoSeEnviaElMovimiento() = runTest {
        transporte.rol=RolUsuario.TESORERIA;val acceso=accesoLocal();acceso.autenticar("tesoreria","valida");almacen.fallarGuardado=true
        val antes=transporte.peticiones.size
        try { RepositorioJuntaVecinal(acceso).registrarMovimiento("Agua","Servicios",1000,TipoMovimiento.GASTO);fail() }
        catch(error: FalloApi) { assertEquals("ALMACENAMIENTO_NO_DISPONIBLE",error.codigo) }
        assertEquals(antes,transporte.peticiones.size)
    }
}
