package com.example.juntavecinal_grupox.repository
import com.example.juntavecinal_grupox.model.*

interface AlmacenamientoLocal {
    suspend fun leerSesion(entorno: String): SesionGuardada?
    suspend fun guardarSesion(entorno: String, sesion: SesionGuardada)
    suspend fun leerEntrada(identidad: String, clave: ClaveCache): EntradaCache?
    suspend fun guardarEntrada(identidad: String, clave: ClaveCache, entrada: EntradaCache)
    suspend fun invalidarEntradas(entorno: String, identidad: String)
    suspend fun obtenerClaveReintento(entorno: String, identidad: String, operacion: String, huella: String): String
    suspend fun confirmarReintento(entorno: String, identidad: String, clave: String)
    suspend fun borrarTodo()
}
