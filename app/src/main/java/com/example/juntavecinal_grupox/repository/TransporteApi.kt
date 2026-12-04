package com.example.juntavecinal_grupox.repository
import com.example.juntavecinal_grupox.model.ServicioBackend
import com.google.gson.JsonObject
interface TransporteApi {
    suspend fun solicitar(servicio: ServicioBackend, metodo: String, ruta: String, datos: JsonObject? = null,
        token: String? = null, clave: String? = null): JsonObject
}
