package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.model.*
import com.google.gson.JsonObject
import java.util.Locale
import java.util.UUID

class RepositorioRegistros(private val acceso: RepositorioAcceso) {
    suspend fun registrar(nombre: String, usuario: String, correo: String, contrasena: String): ResultadoRegistro {
        val respuesta = acceso.solicitarRegistro(JsonObject().apply {
            addProperty("nombre", nombre.trim())
            addProperty("nombreUsuario", usuario.trim().lowercase(Locale.ROOT))
            addProperty("correo", correo.trim().lowercase(Locale.ROOT))
            addProperty("contrasena", contrasena)
        })
        return convertir {
            ResultadoRegistro(EstadoRegistro.valueOf(respuesta.get("estado").asString), respuesta.get("mensaje").asString,
                respuesta.get("nombreUsuario")?.takeUnless { it.isJsonNull }?.asString)
        }
    }

    suspend fun pendientes(pagina: Int = 0): PaginaRegistros {
        require(pagina >= 0)
        val respuesta = acceso.solicitar(ServicioBackend.USUARIOS, "GET", "/api/v1/registros?pagina=$pagina")
        return convertir {
            PaginaRegistros(respuesta.getAsJsonArray("elementos").map {
                val registro = it.asJsonObject
                RegistroVecino(UUID.fromString(registro.get("idUsuario").asString).toString(),
                    registro.get("nombreUsuario").asString, registro.get("nombre").asString, registro.get("correo").asString,
                    registro.get("creadoEn").asString, registro.get("version").asLong)
            }, respuesta.get("pagina").asInt, respuesta.get("hayMas").asBoolean)
        }
    }

    suspend fun decidir(registro: RegistroVecino, estado: EstadoRegistro, motivo: String) {
        require(estado == EstadoRegistro.APROBADA || estado == EstadoRegistro.RECHAZADA)
        acceso.solicitar(ServicioBackend.USUARIOS, "PATCH", "/api/v1/registros/${UUID.fromString(registro.idUsuario)}/decision",
            JsonObject().apply {
                addProperty("estado", estado.name)
                addProperty("version", registro.version)
                if(estado == EstadoRegistro.RECHAZADA) addProperty("motivo", motivo.trim())
            })
    }

    private inline fun <T> convertir(accion: () -> T): T = try { accion() }
    catch(error: Exception) { throw FalloApi(0, "RESPUESTA_INVALIDA", "El servidor devolvió una respuesta de registro no válida.") }
}
