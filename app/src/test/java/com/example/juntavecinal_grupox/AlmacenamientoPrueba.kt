package com.example.juntavecinal_grupox
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.AlmacenamientoLocal
import java.util.UUID

class AlmacenamientoPrueba : AlmacenamientoLocal {
    var sesion: SesionGuardada?=null
    var entornoActual: String?=null
    val entradas=mutableMapOf<ClaveCache,EntradaCache>()
    val reintentos=mutableMapOf<String,String>()
    var fallarGuardado=false
    override suspend fun leerSesion(entorno: String): SesionGuardada? {
        if(entorno!=entornoActual) { borrarTodo();return null }
        return sesion
    }
    override suspend fun guardarSesion(entorno: String,sesion: SesionGuardada) {
        if(fallarGuardado) error("Fallo de almacenamiento simulado")
        if(this.sesion?.identidad!=sesion.identidad || entornoActual!=entorno) { entradas.clear();reintentos.clear() }
        this.sesion=sesion;entornoActual=entorno
    }
    override suspend fun leerEntrada(identidad: String,clave: ClaveCache)=if(sesion?.identidad==identidad && entornoActual==clave.entorno) entradas[clave] else null
    override suspend fun guardarEntrada(identidad: String,clave: ClaveCache,entrada: EntradaCache) {
        if(fallarGuardado) error("Fallo de almacenamiento simulado")
        if(sesion?.identidad==identidad && entornoActual==clave.entorno) entradas[clave]=entrada
    }
    override suspend fun invalidarEntradas(entorno: String,identidad: String) { if(sesion?.identidad==identidad && entornoActual==entorno) entradas.clear() }
    override suspend fun obtenerClaveReintento(entorno: String,identidad: String,operacion: String,huella: String): String {
        check(!fallarGuardado && sesion?.identidad==identidad && entornoActual==entorno)
        return reintentos.getOrPut("$identidad|$operacion|$huella") { UUID.randomUUID().toString() }
    }
    override suspend fun confirmarReintento(entorno: String,identidad: String,clave: String) { reintentos.entries.removeAll { it.value==clave } }
    override suspend fun borrarTodo() { sesion=null;entornoActual=null;entradas.clear();reintentos.clear() }
}
