package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class PruebasRepositorioAcceso : BasePruebasRemotas() {
    @Test fun autenticaConNombreNormalizadoYSinGuardarLaContrasena() = runTest {
        val usuario=acceso.autenticar(" vecino ","valida")
        assertEquals(RolUsuario.VECINO,usuario.rol)
        assertEquals("vecino",transporte.peticiones.first().datos?.get("nombreUsuario")?.asString)
        assertFalse(transporte.sesion().toString().contains("valida"))
        assertFalse(SesionRemota("secreto-acceso","secreto-renovacion",usuario).toString().contains("secreto"))
    }
    @Test fun credencialesIncorrectasNoCreanSesion() = runTest {
        try { acceso.autenticar("vecino","incorrecta");fail() } catch(error: FalloApi) { assertEquals(401,error.estado) }
        assertNull(acceso.usuarioActual())
    }
    @Test fun renuevaUnaSolaVezAnteConsultasConcurrentes() = runTest {
        acceso.autenticar("vecino","valida");transporte.rechazarTokenInicial=true
        coroutineScope { List(3) { async { acceso.solicitar(ServicioBackend.USUARIOS,"GET","/api/v1/avisos?pagina=0") } }.awaitAll() }
        assertEquals(1,transporte.peticiones.count { it.ruta.endsWith("/renovaciones") })
        assertEquals(3,transporte.peticiones.count { it.token=="token-renovado" })
    }
    @Test fun renovacionRechazadaEliminaLaSesion() = runTest {
        acceso.autenticar("vecino","valida");transporte.rechazarTokenInicial=true;transporte.rechazarRenovacion=true
        try { acceso.solicitar(ServicioBackend.USUARIOS,"GET","/api/v1/avisos?pagina=0");fail() } catch(error: FalloApi) { assertEquals(401,error.estado) }
        assertNull(acceso.usuarioActual())
    }
    @Test fun cerrarSesionDescartaLosTokensAntesDeLaPeticionRemota() = runTest {
        acceso.autenticar("vecino","valida")
        transporte.respuestaAdicional={ peticion->if(peticion.metodo=="DELETE") { assertNull(acceso.usuarioActual());throw FalloApi(0,"SIN_CONEXION","Sin conexión") };null }
        assertFalse(acceso.cerrarSesion());assertNull(acceso.usuarioActual())
    }
    @Test fun configuraSoloHttpsOHttpLocalDeDesarrollo() {
        assertEquals("http://10.0.2.2:8081",ConfiguracionBackend("http://10.0.2.2:8081","","",true).direccion(ServicioBackend.USUARIOS))
        for(url in listOf("http://example.com","http://10.example.com","http://192.168.999.1","https://usuario:clave@example.com","https://example.com?clave=x","https://example.com/ruta")) {
            try { ConfiguracionBackend(url,"","",true).direccion(ServicioBackend.USUARIOS);fail(url) } catch(_: FalloApi) { }
        }
        try { ConfiguracionBackend("http://127.0.0.1:8081","","",false).direccion(ServicioBackend.USUARIOS);fail() } catch(_: FalloApi) { }
    }
}
