package com.example.juntavecinal_grupox

import androidx.lifecycle.ViewModelStore
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import com.example.juntavecinal_grupox.viewmodel.PrincipalViewModel
import com.google.gson.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class ReglaCorutinas : TestWatcher() {
    override fun starting(descripcion: Description) { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    override fun finished(descripcion: Description) { Dispatchers.resetMain() }
}
data class PeticionPrueba(val servicio: ServicioBackend,val metodo: String,val ruta: String,val datos: JsonObject?,val token: String?,val clave: String?)
class TransportePrueba : TransporteApi {
    val peticiones=mutableListOf<PeticionPrueba>()
    var rol=RolUsuario.VECINO
    var rechazarTokenInicial=false
    var rechazarRenovacion=false
    var reservas=listOf<JsonObject>()
    var avisos=listOf<JsonObject>()
    var noLeidos=0L
    var respuestaAdicional: (suspend (PeticionPrueba)->JsonObject?)?=null
    fun idUsuario()=when(rol) { RolUsuario.VECINO->VECINO;RolUsuario.DIRECTIVA->DIRECTIVA;RolUsuario.TESORERIA->TESORERIA }
    fun sesion(token: String="token-inicial")=json("""{"tokenAcceso":"$token","tokenRenovacion":"renovacion-prueba","perfil":{"idUsuario":"${idUsuario()}","nombreUsuario":"${rol.name.lowercase()}","nombre":"Nombre compartido","rol":"${rol.name}"}}""")
    override suspend fun solicitar(servicio: ServicioBackend,metodo: String,ruta: String,datos: JsonObject?,token: String?,clave: String?): JsonObject {
        val peticion=PeticionPrueba(servicio,metodo,ruta,datos?.deepCopy(),token,clave);peticiones.add(peticion)
        respuestaAdicional?.invoke(peticion)?.let { return it }
        if(ruta=="/api/v1/sesiones") {
            if(datos?.get("contrasena")?.asString!="valida") throw FalloApi(401,"ACCESO_INVALIDO","Usuario o contraseña incorrectos.")
            return sesion()
        }
        if(ruta.endsWith("/sesiones/renovaciones")) {
            if(rechazarRenovacion) throw FalloApi(401,"RENOVACION_INVALIDA","La sesión venció.")
            return sesion("token-renovado")
        }
        if(rechazarTokenInicial && token=="token-inicial") throw FalloApi(401,"SESION_INVALIDA","Inicia sesión.")
        if(metodo=="DELETE") return JsonObject()
        if(ruta=="/api/v1/usuarios/actual") return sesion().getAsJsonObject("perfil")
        if(ruta.startsWith("/api/v1/reservas?") && metodo=="GET") return pagina(reservas,ruta)
        if(ruta.startsWith("/api/v1/avisos?") && metodo=="GET") return pagina(avisos,ruta).apply { addProperty("noLeidos",noLeidos) }
        if(ruta.startsWith("/api/v1/disponibilidad")) return json("""{"bloques":[{"hora":"09:00","disponible":false},{"hora":"11:00","disponible":true}]}""")
        if(ruta.startsWith("/api/v1/finanzas/resumen")) return json("""{"totalIngresos":9223372036854775808,"totalGastos":3,"saldo":9223372036854775805,"ingresosPorCategoria":{"Cuotas":9223372036854775808},"gastosPorCategoria":{"Agua":3},"puedeVerDetalle":true,"puedeRegistrar":true}""")
        if(ruta.startsWith("/api/v1/movimientos?") && metodo=="GET") return pagina(emptyList(),ruta)
        if(ruta.endsWith("/pago") && metodo=="GET") return json("""{"pagada":false}""")
        return JsonObject()
    }
    private fun pagina(elementos: List<JsonObject>,ruta: String): JsonObject {
        val numero=ruta.substringAfter('?').split('&').firstOrNull { it.startsWith("pagina=") }?.substringAfter('=')?.toInt() ?: 0
        return JsonObject().apply { addProperty("pagina",numero);addProperty("totalElementos",elementos.size);add("elementos",JsonArray().apply { elementos.drop(numero*20).take(20).forEach { add(it) } }) }
    }
    companion object {
        const val VECINO="00000000-0000-0000-0000-000000000001"
        const val DIRECTIVA="00000000-0000-0000-0000-000000000002"
        const val TESORERIA="00000000-0000-0000-0000-000000000003"
        const val RESERVA="00000000-0000-0000-0000-000000000004"
        fun json(texto: String)=JsonParser.parseString(texto).asJsonObject
        fun reserva(solicitante: String=VECINO)=json("""{"id":"$RESERVA","idSolicitante":"$solicitante","nombreSolicitante":"Nombre compartido","fecha":"2027-01-15","hora":"09:00","motivo":"Taller","estado":"PENDIENTE","version":7}""")
        fun aviso(id: Int)=json("""{"id":"00000000-0000-0000-0001-${id.toString().padStart(12,'0')}","titulo":"Aviso","mensaje":"Mensaje","creadoEn":"2026-12-04T03:30:00Z","leidoEn":null}""")
    }
}
open class BasePruebasRemotas {
    @get:Rule val corutinas=ReglaCorutinas()
    protected val transporte=TransportePrueba()
    protected val acceso=RepositorioAcceso(transporte)
    private val almacen=ViewModelStore()
    protected fun modelo(): PrincipalViewModel = PrincipalViewModel(acceso).also { almacen.put("principal",it) }
    @After fun cerrarModelos() { almacen.clear() }
}
