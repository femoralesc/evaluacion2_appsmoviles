package com.example.juntavecinal_grupox.repository

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.example.juntavecinal_grupox.model.*
import com.google.gson.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class AlmacenamientoAndroid(private val base: BaseDatosLocal, private val cifrado: CifradoLocal = CifradoLocal()) : AlmacenamientoLocal {
    private val candado=Mutex()
    private suspend fun <T> operar(accion: ()->T): T = withContext(Dispatchers.IO) { candado.withLock { accion() } }
    private fun sesionActual(entorno: String,identidad: String): Boolean = base.readableDatabase.rawQuery(
        "SELECT 1 FROM sesion WHERE id=1 AND entorno=? AND identidad=?",arrayOf(entorno,identidad)).use { it.moveToFirst() }
    private fun permiteEntrada(identidad: String,clave: ClaveCache): Boolean = base.readableDatabase.rawQuery(
        "SELECT 1 FROM sesion WHERE id=1 AND entorno=? AND identidad=? AND usuario=? AND rol=?",
        arrayOf(clave.entorno,identidad,clave.usuario,clave.rol.name)).use { it.moveToFirst() }
    override suspend fun leerSesion(entorno: String): SesionGuardada? = operar {
        val fila=base.readableDatabase.rawQuery("SELECT entorno,identidad,contenido FROM sesion WHERE id=1",null).use {
            if(!it.moveToFirst()) null else Triple(it.getString(0),it.getString(1),it.getBlob(2))
        } ?: return@operar null
        if(fila.first!=entorno) { limpiar();return@operar null }
        try {
            val datos=JsonParser.parseString(cifrado.descifrar(fila.third,"sesion|$entorno|${fila.second}")).asJsonObject
            SesionGuardada(fila.second,ConversorRespuestas().sesion(datos),datos.get("validadaEn").asLong)
        } catch(error: Exception) { limpiar();null }
    }
    override suspend fun guardarSesion(entorno: String,sesion: SesionGuardada) = operar {
        val perfil=sesion.sesion.usuario
        val datos=JsonObject().apply {
            addProperty("tokenAcceso",sesion.sesion.tokenAcceso);addProperty("tokenRenovacion",sesion.sesion.tokenRenovacion)
            addProperty("validadaEn",sesion.validadaEn)
            add("perfil",JsonObject().apply { addProperty("idUsuario",perfil.id);addProperty("nombreUsuario",perfil.nombreUsuario);addProperty("nombre",perfil.nombre);addProperty("rol",perfil.rol.name) })
        }
        val contenido=cifrado.cifrar(datos.toString(),"sesion|$entorno|${sesion.identidad}")
        val conexion=base.writableDatabase
        conexion.beginTransaction()
        try {
            if(!sesionActual(entorno,sesion.identidad)) { conexion.delete("cache",null,null);conexion.delete("reintentos",null,null) }
            conexion.insertWithOnConflict("sesion",null,ContentValues().apply {
                put("id",1);put("entorno",entorno);put("identidad",sesion.identidad);put("usuario",perfil.id);put("rol",perfil.rol.name);put("contenido",contenido)
            },SQLiteDatabase.CONFLICT_REPLACE).also { check(it!=-1L) }
            conexion.setTransactionSuccessful()
        } finally { conexion.endTransaction() }
        Unit
    }
    override suspend fun leerEntrada(identidad: String,clave: ClaveCache): EntradaCache? = operar {
        if(!permiteEntrada(identidad,clave)) return@operar null
        base.readableDatabase.rawQuery("SELECT contenido,actualizada_en FROM cache WHERE entorno=? AND usuario=? AND rol=? AND recurso=?",
            arrayOf(clave.entorno,clave.usuario,clave.rol.name,clave.recurso)).use {
            if(!it.moveToFirst()) null else try { EntradaCache(cifrado.descifrar(it.getBlob(0),clave.identificadorCifrado()),it.getLong(1)) }
            catch(error: Exception) { null }
        }
    }
    override suspend fun guardarEntrada(identidad: String,clave: ClaveCache,entrada: EntradaCache) = operar {
        require(entrada.contenido.toByteArray(Charsets.UTF_8).size<=512*1024)
        val conexion=base.writableDatabase
        conexion.beginTransaction()
        try {
            if(permiteEntrada(identidad,clave)) {
                conexion.insertWithOnConflict("cache",null,ContentValues().apply {
                    put("entorno",clave.entorno);put("usuario",clave.usuario);put("rol",clave.rol.name);put("recurso",clave.recurso)
                    put("contenido",cifrado.cifrar(entrada.contenido,clave.identificadorCifrado()));put("actualizada_en",entrada.actualizadaEn)
                },SQLiteDatabase.CONFLICT_REPLACE).also { check(it!=-1L) }
                conexion.execSQL("DELETE FROM cache WHERE rowid IN (SELECT rowid FROM cache ORDER BY actualizada_en DESC,rowid DESC LIMIT -1 OFFSET 100)")
                conexion.delete("cache","actualizada_en<?",arrayOf((entrada.actualizadaEn-PoliticaCache().duracionMaxima).toString()))
            }
            conexion.setTransactionSuccessful()
        } finally { conexion.endTransaction() }
    }
    override suspend fun invalidarEntradas(entorno: String,identidad: String) = operar {
        if(sesionActual(entorno,identidad)) base.writableDatabase.delete("cache",null,null)
        Unit
    }
    override suspend fun obtenerClaveReintento(entorno: String,identidad: String,operacion: String,huella: String): String = operar {
        check(sesionActual(entorno,identidad)) { "La sesión local cambió." }
        val conexion=base.writableDatabase
        conexion.beginTransaction()
        try {
            val anterior=conexion.rawQuery("SELECT clave FROM reintentos WHERE entorno=? AND identidad=? AND operacion=? AND huella=?",arrayOf(entorno,identidad,operacion,huella)).use { if(it.moveToFirst()) it.getString(0) else null }
            val clave=anterior ?: UUID.randomUUID().toString().also { nueva ->
                conexion.insertOrThrow("reintentos",null,ContentValues().apply { put("entorno",entorno);put("identidad",identidad);put("operacion",operacion);put("huella",huella);put("clave",nueva) })
            }
            conexion.setTransactionSuccessful();clave
        } finally { conexion.endTransaction() }
    }
    override suspend fun confirmarReintento(entorno: String,identidad: String,clave: String) = operar {
        base.writableDatabase.delete("reintentos","entorno=? AND identidad=? AND clave=?",arrayOf(entorno,identidad,clave));Unit
    }
    private fun limpiar() {
        try {
            val conexion=base.writableDatabase
            conexion.beginTransaction()
            try { conexion.delete("cache",null,null);conexion.delete("reintentos",null,null);conexion.delete("sesion",null,null);conexion.setTransactionSuccessful() }
            finally { conexion.endTransaction() }
        } finally { cifrado.borrarClave() }
    }
    override suspend fun borrarTodo() = operar { limpiar() }
}
