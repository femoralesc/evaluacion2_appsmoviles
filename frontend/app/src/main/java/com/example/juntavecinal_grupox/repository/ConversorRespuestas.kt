package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.model.*
import com.google.gson.*
import java.math.BigInteger
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.*

class ConversorRespuestas {
    private val formato = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT)
    fun fechaServidor(fecha: String): String = LocalDate.parse(fecha,formato).toString()
    fun fechaVisible(fecha: String): String = LocalDate.parse(fecha).format(formato)
    fun texto(datos: JsonObject, campo: String): String = datos.get(campo)?.takeUnless { it.isJsonNull }?.asString ?: throw respuestaInvalida()
    fun entero(datos: JsonObject, campo: String): BigInteger = texto(datos,campo).toBigDecimal().toBigIntegerExact()
    fun usuario(datos: JsonObject): Usuario = Usuario(texto(datos,"idUsuario"),texto(datos,"nombreUsuario"),texto(datos,"nombre"),RolUsuario.valueOf(texto(datos,"rol")))
    fun sesion(datos: JsonObject): SesionRemota = SesionRemota(texto(datos,"tokenAcceso"),texto(datos,"tokenRenovacion"),usuario(datos.getAsJsonObject("perfil")))
    fun reserva(datos: JsonObject): Reserva = Reserva(texto(datos,"id"),texto(datos,"nombreSolicitante"),fechaVisible(texto(datos,"fecha")),
        texto(datos,"hora").take(5),texto(datos,"motivo"),EstadoReserva.valueOf(texto(datos,"estado")),texto(datos,"idSolicitante"),entero(datos,"version").longValueExact())
    fun movimiento(datos: JsonObject): MovimientoFinanciero = MovimientoFinanciero(texto(datos,"id"),texto(datos,"titulo"),texto(datos,"categoria"),
        entero(datos,"montoEnPesos").longValueExact(),fechaVisible(texto(datos,"fecha")),TipoMovimiento.valueOf(texto(datos,"tipo")),datos.get("idReserva")?.takeUnless { it.isJsonNull }?.asString)
    fun aviso(datos: JsonObject,idUsuario: String): Aviso = Aviso(texto(datos,"id"),idUsuario,texto(datos,"titulo"),texto(datos,"mensaje"),
        OffsetDateTime.parse(texto(datos,"creadoEn")).atZoneSameInstant(ZoneId.of("America/Santiago")).format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm")),
        datos.get("leidoEn")?.isJsonNull == false)
    fun <T> pagina(datos: JsonObject, convertir: (JsonObject)->T): PaginaRemota<T> = PaginaRemota(datos.getAsJsonArray("elementos").map { convertir(it.asJsonObject) },
        entero(datos,"pagina").intValueExact(),entero(datos,"totalElementos").longValueExact(),datos.get("noLeidos")?.asLong ?: 0)
    fun resumen(datos: JsonObject, rol: RolUsuario, mes: YearMonth): ResumenFinanciero {
        fun categorias(campo: String) = datos.getAsJsonObject(campo).entrySet().associate { it.key to it.value.asBigDecimal.toBigIntegerExact() }
        return ResumenFinanciero(rol.tituloFinanciero,mes.format(DateTimeFormatter.ofPattern("MMMM uuuu",Locale.forLanguageTag("es-CL"))),
            entero(datos,"totalIngresos"),entero(datos,"totalGastos"),categorias("ingresosPorCategoria"),categorias("gastosPorCategoria"),emptyList(),
            rol.puedeVerDetalleFinanciero && datos.get("puedeVerDetalle").asBoolean,rol.puedeRegistrarMovimientos && datos.get("puedeRegistrar").asBoolean)
    }
    private fun respuestaInvalida() = FalloApi(0,"RESPUESTA_INVALIDA","El servidor devolvió datos incompletos.")
}
