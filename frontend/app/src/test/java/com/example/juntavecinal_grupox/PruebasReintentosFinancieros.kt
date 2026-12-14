package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class PruebasReintentosFinancieros : BasePruebasRemotas() {
    @Test fun falloDeConexionConservaLaClaveHastaConfirmarElMovimiento() = runTest {
        transporte.rol=RolUsuario.TESORERIA;acceso.autenticar("tesoreria","valida")
        val repositorio=RepositorioJuntaVecinal(acceso)
        var fallar=true
        transporte.respuestaAdicional={ peticion->if(peticion.ruta=="/api/v1/movimientos" && fallar) { fallar=false;throw FalloApi(0,"SIN_CONEXION","No se confirmó") };null }
        try { repositorio.registrarMovimiento(" Agua "," Servicios ",Long.MAX_VALUE,TipoMovimiento.GASTO);fail() } catch(_: FalloApi) { }
        acceso.actualizarPerfil()
        repositorio.registrarMovimiento("Agua","Servicios",Long.MAX_VALUE,TipoMovimiento.GASTO)
        repositorio.registrarMovimiento("Agua","Servicios",Long.MAX_VALUE,TipoMovimiento.GASTO)
        val altas=transporte.peticiones.filter { it.ruta=="/api/v1/movimientos" }
        assertEquals(altas[0].clave,altas[1].clave);assertNotEquals(altas[1].clave,altas[2].clave)
        assertEquals("9223372036854775807",altas[0].datos!!.get("montoEnPesos").asString)
    }
    @Test fun renovarLaSesionNoCambiaLaClaveNiLosDatosDelPago() = runTest {
        transporte.rol=RolUsuario.TESORERIA;acceso.autenticar("tesoreria","valida");transporte.rechazarTokenInicial=true
        transporte.respuestaAdicional={ peticion->if(peticion.ruta=="/api/v1/usuarios/actual") transporte.sesion().getAsJsonObject("perfil") else null }
        RepositorioJuntaVecinal(acceso).registrarPago(TransportePrueba.RESERVA,15000)
        val pagos=transporte.peticiones.filter { it.ruta.endsWith("/pago") }
        assertEquals(2,pagos.size);assertEquals(pagos[0].clave,pagos[1].clave);assertEquals(pagos[0].datos,pagos[1].datos)
    }
    @Test fun unPagoConOtrosDatosNoReutilizaLaClaveAnterior() {
        val claves=RegistroReintentos()
        assertEquals(claves.obtener("sesion","pago","1000"),claves.obtener("sesion","pago","1000"))
        assertNotEquals(claves.obtener("sesion","pago","1000"),claves.obtener("sesion","pago","2000"))
        assertNotEquals(claves.obtener("sesion","pago","1000"),claves.obtener("otra","pago","1000"))
    }
}
