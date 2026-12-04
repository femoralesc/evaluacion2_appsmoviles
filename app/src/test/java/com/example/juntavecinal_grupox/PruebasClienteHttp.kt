package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.test.runTest
import org.junit.*
import org.junit.Assert.*
import com.google.gson.JsonObject
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PruebasClienteHttp {
    private lateinit var servidor: HttpServer
    private lateinit var cliente: ClienteHttp
    @Before fun preparar() {
        servidor=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        val base="http://127.0.0.1:"+servidor.address.port
        cliente=ClienteHttp(ConfiguracionBackend(base,base,base,true));servidor.start()
    }
    @After fun cerrar() { servidor.stop(0) }
    @Test fun enviaPatchConTokenYClaveSinModificarElImporte() = runTest {
        servidor.createContext("/api/v1/prueba") { intercambio ->
            assertEquals("PATCH",intercambio.requestMethod);assertEquals("Bearer token-de-prueba",intercambio.requestHeaders.getFirst("Authorization"))
            assertEquals("clave-prueba",intercambio.requestHeaders.getFirst("Idempotency-Key"))
            assertTrue(intercambio.requestBody.bufferedReader().readText().contains("9223372036854775807"))
            val respuesta="{\"guardado\":true}".toByteArray();intercambio.responseHeaders.add("Content-Type","application/json")
            intercambio.sendResponseHeaders(200,respuesta.size.toLong());intercambio.responseBody.use { it.write(respuesta) }
        }
        val respuesta=cliente.solicitar(ServicioBackend.FINANZAS,"PATCH","/api/v1/prueba",JsonObject().apply { addProperty("montoEnPesos",Long.MAX_VALUE) },"token-de-prueba","clave-prueba")
        assertTrue(respuesta.get("guardado").asBoolean)
    }
    @Test fun noSigueRedireccionesConCredenciales() = runTest {
        var redirigido=false
        servidor.createContext("/api/v1/prueba") { it.responseHeaders.add("Location","/api/v1/destino");it.sendResponseHeaders(302,-1);it.close() }
        servidor.createContext("/api/v1/destino") { redirigido=true;it.sendResponseHeaders(204,-1);it.close() }
        try { cliente.solicitar(ServicioBackend.USUARIOS,"GET","/api/v1/prueba",token="token-de-prueba");fail() }
        catch(error: FalloApi) { assertEquals(302,error.estado) }
        assertFalse(redirigido)
    }
    @Test fun aceptaUnaRespuesta204SinIntentarLeerJson() = runTest {
        servidor.createContext("/api/v1/prueba") { it.sendResponseHeaders(204,-1);it.close() }
        assertEquals(0,cliente.solicitar(ServicioBackend.USUARIOS,"DELETE","/api/v1/prueba").size())
    }
    @Test fun respuestaNoJsonSePresentaComoErrorControlado() = runTest {
        servidor.createContext("/api/v1/prueba") { val respuesta="Respuesta no válida".toByteArray();it.sendResponseHeaders(200,respuesta.size.toLong());it.responseBody.use { cuerpo->cuerpo.write(respuesta) } }
        try { cliente.solicitar(ServicioBackend.USUARIOS,"GET","/api/v1/prueba");fail() }
        catch(error: FalloApi) { assertEquals("RESPUESTA_INVALIDA",error.codigo) }
    }
    @Test fun recuperaUnaLecturaSiSeCierraLaConexionReutilizada() = runTest {
        ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1")).use { puerto ->
            puerto.soTimeout=5000
            val ejecutor=Executors.newSingleThreadExecutor()
            val atencion=ejecutor.submit {
                puerto.accept().use { conexion ->
                    conexion.soTimeout=5000
                    val entrada=conexion.getInputStream().bufferedReader()
                    leerCabecera(entrada)
                    responderCorrectamente(conexion)
                    // Simula un intermediario que cierra el socket al recibir otra lectura.
                    leerCabecera(entrada)
                }
                puerto.accept().use { conexion ->
                    conexion.soTimeout=5000
                    leerCabecera(conexion.getInputStream().bufferedReader())
                    responderCorrectamente(conexion)
                }
            }
            try {
                val base="http://127.0.0.1:${puerto.localPort}"
                val transporte=ClienteHttp(ConfiguracionBackend(base,base,base,true))
                assertTrue(transporte.solicitar(ServicioBackend.RESERVAS,"GET","/api/v1/prueba").get("correcta").asBoolean)
                assertTrue(transporte.solicitar(ServicioBackend.RESERVAS,"GET","/api/v1/prueba").get("correcta").asBoolean)
                atencion.get(5,TimeUnit.SECONDS)
            } finally { ejecutor.shutdownNow() }
        }
    }
    @Test fun noRepiteUnaEscrituraCuandoSePierdeLaRespuesta() = runTest {
        ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1")).use { puerto ->
            puerto.soTimeout=5000
            val ejecutor=Executors.newSingleThreadExecutor()
            val atencion=ejecutor.submit {
                puerto.accept().use { conexion ->
                    conexion.soTimeout=5000
                    val entrada=conexion.getInputStream().bufferedReader()
                    leerCabecera(entrada)
                    responderCorrectamente(conexion)
                    val escritura=leerCabecera(entrada)
                    assertTrue(escritura.startsWith("POST "))
                    // La respuesta se pierde después de recibir la escritura.
                }
            }
            try {
                val base="http://127.0.0.1:${puerto.localPort}"
                val transporte=ClienteHttp(ConfiguracionBackend(base,base,base,true))
                transporte.solicitar(ServicioBackend.RESERVAS,"GET","/api/v1/prueba")
                try {
                    transporte.solicitar(ServicioBackend.RESERVAS,"POST","/api/v1/prueba",JsonObject())
                    fail("Una escritura sin respuesta debe requerir una consulta antes de reintentar.")
                } catch(error: FalloApi) { assertEquals("RESULTADO_DESCONOCIDO",error.codigo) }
                atencion.get(5,TimeUnit.SECONDS)
                puerto.soTimeout=300
                try { puerto.accept().use { fail("La escritura no debe enviarse por otra conexión automáticamente.") } }
                catch(esperado: java.net.SocketTimeoutException) { }
            } finally { ejecutor.shutdownNow() }
        }
    }
    private fun leerCabecera(entrada: java.io.BufferedReader): String {
        val primera=entrada.readLine() ?: error("No se recibió la solicitud HTTP.")
        while(true) { val linea=entrada.readLine(); if(linea==null || linea.isEmpty()) break }
        return primera
    }
    private fun responderCorrectamente(conexion: Socket) {
        val cuerpo="{\"correcta\":true}"
        conexion.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${cuerpo.toByteArray().size}\r\nConnection: keep-alive\r\n\r\n$cuerpo".toByteArray())
            flush()
        }
    }
}
