package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.model.*
import com.google.gson.*
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ClienteHttp(private val configuracion: ConfiguracionBackend = ConfiguracionBackend()) : TransporteApi {
    private val cliente = OkHttpClient.Builder().connectTimeout(5,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS)
        .callTimeout(25,TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()
    // Las lecturas pueden recuperar una conexión cerrada sin repetir escrituras.
    private val clienteLecturas = cliente.newBuilder().retryOnConnectionFailure(true).build()
    override suspend fun solicitar(servicio: ServicioBackend, metodo: String, ruta: String, datos: JsonObject?, token: String?, clave: String?): JsonObject = withContext(Dispatchers.IO) {
        require(ruta.startsWith("/api/v1/") && !ruta.contains("://"))
        val solicitud = Request.Builder().url(configuracion.direccion(servicio)+ruta).header("Accept","application/json")
            .header("Cache-Control","no-store")
        if(token != null) solicitud.header("Authorization","Bearer $token")
        if(clave != null) solicitud.header("Idempotency-Key",clave)
        val cuerpo = if(metodo in listOf("POST","PUT","PATCH")) (datos?.toString() ?: "{}").toRequestBody("application/json; charset=utf-8".toMediaType()) else null
        try {
            val clienteSolicitud = if(metodo=="GET") clienteLecturas else cliente
            clienteSolicitud.newCall(solicitud.method(metodo,cuerpo).build()).execute().use { respuesta ->
                val texto = respuesta.body?.string().orEmpty()
                val objeto = if(texto.isBlank()) JsonObject() else runCatching { JsonParser.parseString(texto).asJsonObject }.getOrNull()
                if(!respuesta.isSuccessful) {
                    val mensaje = objeto?.get("mensaje")?.takeIf { it.isJsonPrimitive }?.asString
                    throw FalloApi(respuesta.code,objeto?.get("codigo")?.asString ?: "ERROR_HTTP",
                        mensaje?.takeIf { it.length <= 500 } ?: "No se pudo completar la operación. Inténtalo nuevamente.")
                }
                objeto ?: throw FalloApi(0,"RESPUESTA_INVALIDA","El servidor devolvió una respuesta no válida.")
            }
        } catch(error: IOException) {
            java.util.logging.Logger.getLogger("ConexionBackend").warning(
                "Fallo de red en $metodo ${servicio.name}: ${error.javaClass.simpleName}")
            if(metodo!="GET") throw FalloApi(0,"RESULTADO_DESCONOCIDO","No se pudo confirmar la operación. Actualiza los datos antes de repetirla.",error)
            throw FalloApi(0,"SIN_CONEXION","No se pudo conectar con el servidor. Comprueba tu conexión e inténtalo nuevamente.",error)
        }
    }
}
