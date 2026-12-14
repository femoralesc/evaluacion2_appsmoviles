package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.model.*
import com.google.gson.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.util.UUID

class RepositorioAcceso(
    private val transporte: TransporteApi = ClienteHttp(),
    private val almacenamiento: AlmacenamientoLocal? = null,
    private val entorno: String = "temporal",
    private val reloj: ()->Long = System::currentTimeMillis
) {
    private val candado=Mutex()
    private val conversor=ConversorRespuestas()
    private val politica=PoliticaCache()
    private val reintentosTemporales=RegistroReintentos()
    private val _estadoCache=MutableStateFlow(EstadoCache())
    val estadoCache=_estadoCache.asStateFlow()
    val tienePersistencia get() = almacenamiento!=null
    @Volatile private var sesion: SesionRemota?=null
    @Volatile private var identidad: String?=null
    @Volatile private var validadaEn=0L
    @Volatile private var redNoDisponible=false
    fun usuarioActual(): Usuario?=sesion?.usuario
    fun identidadSesion(): String=identidad ?: throw FalloApi(401,"SESION_VENCIDA","Inicia sesión para continuar.")
    fun comenzarActualizacion() {
        redNoDisponible=false
        _estadoCache.update { it.copy(perfilVerificado=false,recursosGuardados=emptyMap()) }
    }
    suspend fun restaurarSesion(): Usuario? {
        val guardada=try { almacenamiento?.leerSesion(entorno) } catch(error: CancellationException) { throw error }
        catch(error: Exception) { avisoPersistencia();null } ?: return null
        candado.withLock { sesion=guardada.sesion;identidad=guardada.identidad;validadaEn=guardada.validadaEn }
        return try { actualizarPerfil() }
        catch(error: FalloApi) {
            if(esFalloTemporal(error) && politica.vigente(validadaEn,reloj())) guardada.sesion.usuario
            else { candado.withLock { invalidarActual() };throw FalloApi(401,"VALIDACION_NECESARIA","Conéctate e inicia sesión para volver a consultar tus datos.") }
        }
    }
    suspend fun actualizarPerfil(): Usuario {
        val idAnterior=identidadSesion()
        val perfil=conversor.usuario(solicitar(ServicioBackend.USUARIOS,"GET","/api/v1/usuarios/actual"))
        return candado.withLock {
            val actual=sesion ?: throw FalloApi(401,"SESION_VENCIDA","Inicia sesión para continuar.")
            exigirIdentidad(idAnterior)
            if(actual.usuario.id!=perfil.id) { invalidarActual();throw FalloApi(401,"IDENTIDAD_INVALIDA","Vuelve a iniciar sesión.") }
            if(actual.usuario.rol!=perfil.rol) {
                intentarGuardar { almacenamiento?.invalidarEntradas(entorno,idAnterior) }
                _estadoCache.update { it.copy(recursosGuardados=emptyMap()) }
            }
            sesion=SesionRemota(actual.tokenAcceso,actual.tokenRenovacion,perfil)
            validadaEn=reloj();redNoDisponible=false
            persistirSesion()
            _estadoCache.update { it.copy(perfilVerificado=true) }
            perfil
        }
    }
    suspend fun autenticar(nombre: String,contrasena: String): Usuario = candado.withLock {
        val datos=JsonObject().apply { addProperty("nombreUsuario",nombre.trim());addProperty("contrasena",contrasena) }
        val nueva=conversor.sesion(transporte.solicitar(ServicioBackend.USUARIOS,"POST","/api/v1/sesiones",datos))
        sesion=nueva;identidad=UUID.randomUUID().toString();validadaEn=reloj();redNoDisponible=false
        _estadoCache.value=EstadoCache(perfilVerificado=true)
        persistirSesion()
        nueva.usuario
    }
    suspend fun solicitarRegistro(datos: JsonObject): JsonObject {
        check(sesion == null) { "Cierra la sesión antes de registrar otra cuenta." }
        // Las credenciales solo viajan al backend; no se guardan en sesión ni en caché.
        return transporte.solicitar(ServicioBackend.USUARIOS, "POST", "/api/v1/registros", datos)
    }
    suspend fun solicitar(servicio: ServicioBackend,metodo: String,ruta: String,datos: JsonObject?=null,clave: String?=null): JsonObject {
        val idAnterior=identidadSesion()
        val anterior=sesion!!
        val recurso="${servicio.name}|$ruta"
        val cacheable=metodo=="GET" && politica.permiteRecurso(recurso)
        val claveCache=ClaveCache(entorno,anterior.usuario.id,anterior.usuario.rol,recurso)
        if(metodo!="GET") {
            if(redNoDisponible || (tienePersistencia && _estadoCache.value.soloConsulta))
                throw FalloApi(0,"SOLO_CONSULTA","Actualiza los datos con conexión antes de realizar cambios.")
            actualizarPerfil()
        }
        if(redNoDisponible && cacheable) return leerGuardado(idAnterior,claveCache)
        try {
            val respuesta=solicitarRed(idAnterior,servicio,metodo,ruta,datos,clave)
            exigirIdentidad(idAnterior)
            if(cacheable) {
                intentarGuardar { almacenamiento?.guardarEntrada(idAnterior,claveCache,EntradaCache(respuesta.toString(),reloj())) }
                _estadoCache.update { it.copy(recursosGuardados=it.recursosGuardados-recurso) }
            } else if(metodo!="GET") {
                intentarGuardar { almacenamiento?.invalidarEntradas(entorno,idAnterior) }
                _estadoCache.update { it.copy(recursosGuardados=emptyMap()) }
            }
            return respuesta
        } catch(error: FalloApi) {
            if(error.estado==401 && identidad==null) throw error
            exigirIdentidad(idAnterior)
            if(error.codigo=="PERFIL_INACTIVO") candado.withLock { if(identidad==idAnterior) invalidarActual() }
            if(esFalloTemporal(error)) {
                if(error.estado==0) redNoDisponible=true
                _estadoCache.update { it.copy(perfilVerificado=false) }
                if(cacheable) return leerGuardado(idAnterior,claveCache)
            }
            throw error
        }
    }
    private suspend fun leerGuardado(idAnterior: String,clave: ClaveCache): JsonObject {
        exigirIdentidad(idAnterior)
        if(!politica.vigente(validadaEn,reloj())) {
            candado.withLock { if(identidad==idAnterior) invalidarActual() }
            throw FalloApi(401,"VALIDACION_NECESARIA","Conéctate e inicia sesión para volver a consultar tus datos.")
        }
        val entrada=try { almacenamiento?.leerEntrada(idAnterior,clave) } catch(error: CancellationException) { throw error }
        catch(error: Exception) { avisoPersistencia();null }
        exigirIdentidad(idAnterior)
        if(entrada!=null && politica.vigente(entrada.actualizadaEn,reloj())) {
            val contenido=runCatching { JsonParser.parseString(entrada.contenido).asJsonObject }.getOrNull()
            if(contenido!=null) {
                _estadoCache.update { it.copy(recursosGuardados=it.recursosGuardados+(clave.recurso to entrada.actualizadaEn)) }
                return contenido
            }
        }
        throw FalloApi(0,"SIN_DATOS_GUARDADOS","No hay una copia guardada vigente de estos datos. Conecta y pulsa Actualizar.")
    }
    private suspend fun solicitarRed(idAnterior: String,servicio: ServicioBackend,metodo: String,ruta: String,datos: JsonObject?,clave: String?): JsonObject {
        val anterior=sesion ?: throw FalloApi(401,"SESION_VENCIDA","Inicia sesión para continuar.")
        return try { transporte.solicitar(servicio,metodo,ruta,datos,anterior.tokenAcceso,clave) }
        catch(error: FalloApi) {
            exigirIdentidad(idAnterior)
            if(error.estado!=401) throw error
            val renovada=candado.withLock {
                exigirIdentidad(idAnterior)
                if(sesion?.tokenAcceso!=anterior.tokenAcceso) sesion!! else {
                    try {
                        conversor.sesion(transporte.solicitar(ServicioBackend.USUARIOS,"POST","/api/v1/sesiones/renovaciones",
                            JsonObject().apply { addProperty("tokenRenovacion",anterior.tokenRenovacion) })).also {
                            sesion=it;validadaEn=reloj();persistirSesion()
                        }
                    } catch(fallo: FalloApi) {
                        if(fallo.estado in listOf(400,401,403)) { invalidarActual();throw FalloApi(401,"SESION_VENCIDA","Tu sesión venció. Vuelve a ingresar.") }
                        throw fallo
                    }
                }
            }
            try { transporte.solicitar(servicio,metodo,ruta,datos,renovada.tokenAcceso,clave) }
            catch(fallo: FalloApi) {
                if(fallo.estado==401) candado.withLock { if(identidad==idAnterior) invalidarActual() }
                throw fallo
            }
        }
    }
    suspend fun obtenerClaveReintento(operacion: String,contenido: String): String {
        val id=identidadSesion()
        if(almacenamiento==null) return reintentosTemporales.obtener(id,operacion,contenido)
        val huella=MessageDigest.getInstance("SHA-256").digest(contenido.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        return try { almacenamiento.obtenerClaveReintento(entorno,id,operacion,huella) }
        catch(error: CancellationException) { throw error }
        catch(error: Exception) { avisoPersistencia();throw FalloApi(0,"ALMACENAMIENTO_NO_DISPONIBLE","No se pudo preparar el registro en este dispositivo. Revisa el espacio disponible.") }
    }
    suspend fun confirmarReintento(clave: String) {
        reintentosTemporales.confirmar(clave)
        intentarGuardar { almacenamiento?.confirmarReintento(entorno,identidadSesion(),clave) }
    }
    suspend fun cerrarSesion(): Boolean {
        val anterior=candado.withLock { val actual=sesion;invalidarActual();actual } ?: return true
        return try { transporte.solicitar(ServicioBackend.USUARIOS,"DELETE","/api/v1/sesiones/actual",token=anterior.tokenAcceso);true }
        catch(error: FalloApi) { error.estado==401 }
    }
    private suspend fun invalidarActual() {
        sesion=null;identidad=null;validadaEn=0;redNoDisponible=false
        _estadoCache.value=EstadoCache()
        intentarGuardar { almacenamiento?.borrarTodo() }
    }
    private suspend fun persistirSesion() {
        val actual=sesion ?: return
        val id=identidad ?: return
        intentarGuardar { almacenamiento?.guardarSesion(entorno,SesionGuardada(id,actual,validadaEn)) }
    }
    private suspend fun intentarGuardar(accion: suspend ()->Unit) {
        try { accion() } catch(error: CancellationException) { throw error }
        catch(error: Exception) { avisoPersistencia() }
    }
    private fun avisoPersistencia() { _estadoCache.update { it.copy(avisoAlmacenamiento="No se pudo actualizar el almacenamiento del dispositivo. Revisa el espacio disponible.") } }
    private fun exigirIdentidad(id: String) { if(identidad!=id) throw CancellationException("La sesión cambió.") }
    private fun esFalloTemporal(error: FalloApi)=error.estado in listOf(0,502,503,504) && error.codigo !in listOf("CONFIGURACION_INVALIDA","RESPUESTA_INVALIDA","SOLO_CONSULTA")
}
