package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.BuildConfig
import com.example.juntavecinal_grupox.model.*
import java.net.URI

class ConfiguracionBackend(
    private val usuarios: String = BuildConfig.URL_USUARIOS,
    private val reservas: String = BuildConfig.URL_RESERVAS,
    private val finanzas: String = BuildConfig.URL_FINANZAS,
    private val permitirHttpLocal: Boolean = BuildConfig.PERMITIR_HTTP_LOCAL
) {
    fun direccion(servicio: ServicioBackend): String {
        val texto = when(servicio) { ServicioBackend.USUARIOS -> usuarios; ServicioBackend.RESERVAS -> reservas; ServicioBackend.FINANZAS -> finanzas }
        val uri = runCatching { URI(texto) }.getOrNull()
        val host = uri?.host.orEmpty()
        val local = esLocal(host)
        if(uri == null || host.isBlank() || uri.userInfo != null || uri.query != null || uri.fragment != null || uri.path !in listOf("", "/") ||
            !(uri.scheme == "https" || (permitirHttpLocal && local && uri.scheme == "http"))) {
            throw FalloApi(0,"CONFIGURACION_INVALIDA","Revisa las direcciones del backend configuradas para esta aplicación.")
        }
        return texto.trimEnd('/')
    }
    fun requiereRedLocal(): Boolean = ServicioBackend.entries.any {
        val host = runCatching { URI(direccion(it)).host }.getOrNull().orEmpty()
        esLocal(host)
    }
    fun identificadorEntorno(): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(listOf(usuarios,reservas,finanzas).joinToString("|") { it.trim().trimEnd('/') }.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    private fun esLocal(host: String): Boolean {
        if(host=="localhost" || host=="127.0.0.1") return true
        val partes=host.split('.').map { it.toIntOrNull() }
        if(partes.size!=4 || partes.any { it==null || it !in 0..255 }) return false
        return partes[0]==10 || (partes[0]==192 && partes[1]==168) || (partes[0]==172 && partes[1] in 16..31)
    }
}
