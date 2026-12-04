package com.example.juntavecinal_grupox.repository
import java.security.MessageDigest
import java.util.UUID

class RegistroReintentos {
    private val claves = object : LinkedHashMap<String,String>(16,0.75f,true) {
        override fun removeEldestEntry(entrada: MutableMap.MutableEntry<String,String>?) = size > 100
    }
    @Synchronized fun obtener(identidadSesion: String, operacion: String, contenido: String): String {
        val huella = MessageDigest.getInstance("SHA-256").digest(contenido.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        return claves.getOrPut("$identidadSesion:$operacion:$huella") { UUID.randomUUID().toString() }
    }
    @Synchronized fun confirmar(clave: String) { claves.entries.removeAll { it.value == clave } }
}
