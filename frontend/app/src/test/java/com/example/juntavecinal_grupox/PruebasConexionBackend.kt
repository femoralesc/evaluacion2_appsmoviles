package com.example.juntavecinal_grupox

import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.time.*
import java.util.*

class PruebasConexionBackend {
    @Test fun consultaLosTresServiciosConLasCuentasRealesSinCrearDatos() = runBlocking {
        Assume.assumeTrue(System.getenv("ANDROID_PROBAR_MICROSERVICIOS")=="true")
        val raiz=generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull {
            File(it,"backend/servicio-usuarios/credenciales-evaluacion.properties").isFile
        } ?: throw AssertionError("No se encontró el archivo privado de evaluación.")
        val claves=Properties().apply { File(raiz,"backend/servicio-usuarios/credenciales-evaluacion.properties").reader(Charsets.UTF_8).use { load(it) } }
        val configuracion=ConfiguracionBackend(System.getenv("ANDROID_USUARIOS_URL") ?: "http://127.0.0.1:8081",
            System.getenv("ANDROID_RESERVAS_URL") ?: "http://127.0.0.1:8080",System.getenv("ANDROID_FINANZAS_URL") ?: "http://127.0.0.1:8082",true)
        for(nombre in listOf("vecino","directiva","tesoreria")) {
            val acceso=RepositorioAcceso(ClienteHttp(configuracion))
            val contrasena=claves.getProperty("EVALUACION_CONTRASENA_"+nombre.uppercase(Locale.ROOT))
            assertTrue("Falta una contraseña de evaluación.",!contrasena.isNullOrBlank() && contrasena!="COMPLETAR_LOCALMENTE")
            val usuario=acceso.autenticar(nombre,contrasena)
            try {
                assertEquals(RolUsuario.valueOf(nombre.uppercase(Locale.ROOT)),usuario.rol)
                assertEquals(usuario,acceso.actualizarPerfil())
                val repositorio=RepositorioJuntaVecinal(acceso)
                val reservas=repositorio.reservas()
                assertTrue(reservas.totalElementos>=reservas.elementos.size)
                if(usuario.rol==RolUsuario.VECINO) assertTrue(reservas.elementos.all { it.idSolicitante==usuario.id })
                val fecha=LocalDate.now(ZoneId.of("America/Santiago")).plusDays(30).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                assertTrue(repositorio.disponibilidad(fecha).all { it in bloquesHorarios })
                val resumen=repositorio.resumen(YearMonth.now(ZoneId.of("America/Santiago")),usuario.rol)
                assertEquals(usuario.rol.puedeVerDetalleFinanciero,resumen.puedeVerDetalle)
                assertEquals(usuario.rol.puedeRegistrarMovimientos,resumen.puedeRegistrar)
                if(usuario.rol.puedeVerDetalleFinanciero) assertTrue(repositorio.movimientos(YearMonth.now(ZoneId.of("America/Santiago"))).totalElementos>=0)
                else exigirFallo(403) { repositorio.movimientos(YearMonth.now(ZoneId.of("America/Santiago"))) }
                assertTrue(RepositorioAvisos(acceso).obtenerAvisos().noLeidos>=0)
                exigirFallo(404) { RepositorioAvisos(acceso).marcarLeido(UUID.randomUUID().toString()) }
                exigirFallo(if(usuario.rol==RolUsuario.TESORERIA) 400 else 403) {
                    repositorio.registrarMovimiento("Prueba sin escritura","Pruebas",if(usuario.rol==RolUsuario.TESORERIA) 0 else 1000,TipoMovimiento.GASTO)
                }
                exigirFallo(if(usuario.rol==RolUsuario.TESORERIA) 404 else 403) { repositorio.registrarPago(UUID.randomUUID().toString(),1000) }
            } finally { assertTrue("No se pudo cerrar la sesión de evaluación.",acceso.cerrarSesion()) }
        }
    }
    private suspend fun exigirFallo(estado: Int,accion: suspend ()->Any) {
        try { accion();fail("Se esperaba que el servidor rechazara la operación.") }
        catch(error: FalloApi) { assertEquals(estado,error.estado) }
    }
}
