package com.example.juntavecinal_grupox.repository
import com.example.juntavecinal_grupox.model.*
import com.google.gson.JsonObject
import java.time.YearMonth
import java.util.UUID

class RepositorioJuntaVecinal(private val acceso: RepositorioAcceso) {
    private val conversor = ConversorRespuestas()
    suspend fun reservas(pagina: Int = 0): PaginaRemota<Reserva> = conversor.pagina(
        acceso.solicitar(ServicioBackend.RESERVAS,"GET","/api/v1/reservas?pagina=$pagina&tamano=20"),conversor::reserva)
    suspend fun disponibilidad(fecha: String): Set<String> {
        val datos = acceso.solicitar(ServicioBackend.RESERVAS,"GET","/api/v1/disponibilidad?fecha="+conversor.fechaServidor(fecha))
        return datos.getAsJsonArray("bloques").map { it.asJsonObject }.filter { it.get("disponible").asBoolean }
            .map { it.get("hora").asString.take(5) }.toSet()
    }
    suspend fun solicitarReserva(fecha: String,hora: String,motivo: String) {
        acceso.solicitar(ServicioBackend.RESERVAS,"POST","/api/v1/reservas",datosReserva(fecha,hora,motivo))
    }
    suspend fun editarReserva(reserva: Reserva,fecha: String,hora: String,motivo: String) {
        acceso.solicitar(ServicioBackend.RESERVAS,"PUT","/api/v1/reservas/${id(reserva.id)}",
            datosReserva(fecha,hora,motivo).apply { addProperty("version",reserva.version) })
    }
    suspend fun cancelarReserva(reserva: Reserva) {
        acceso.solicitar(ServicioBackend.RESERVAS,"PATCH","/api/v1/reservas/${id(reserva.id)}/cancelacion",
            JsonObject().apply { addProperty("version",reserva.version) })
    }
    suspend fun actualizarEstado(reserva: Reserva,estado: EstadoReserva) {
        acceso.solicitar(ServicioBackend.RESERVAS,"PATCH","/api/v1/reservas/${id(reserva.id)}/estado",
            JsonObject().apply { addProperty("version",reserva.version);addProperty("estado",estado.name) })
    }
    suspend fun resumen(mes: YearMonth,rol: RolUsuario): ResumenFinanciero =
        conversor.resumen(acceso.solicitar(ServicioBackend.FINANZAS,"GET","/api/v1/finanzas/resumen?mes=$mes"),rol,mes)
    suspend fun movimientos(mes: YearMonth,pagina: Int = 0): PaginaRemota<MovimientoFinanciero> = conversor.pagina(
        acceso.solicitar(ServicioBackend.FINANZAS,"GET","/api/v1/movimientos?mes=$mes&pagina=$pagina&tamano=20"),conversor::movimiento)
    suspend fun estadoPago(reserva: String): Boolean =
        acceso.solicitar(ServicioBackend.FINANZAS,"GET","/api/v1/reservas/${id(reserva)}/pago").get("pagada").asBoolean
    suspend fun registrarPago(reserva: String,monto: Long) {
        escribirFinanzas("/api/v1/reservas/${id(reserva)}/pago",JsonObject().apply { addProperty("montoEnPesos",monto) })
    }
    suspend fun registrarMovimiento(titulo: String,categoria: String,monto: Long,tipo: TipoMovimiento) {
        escribirFinanzas("/api/v1/movimientos",JsonObject().apply {
            addProperty("titulo",titulo.trim());addProperty("categoria",categoria.trim());addProperty("montoEnPesos",monto);addProperty("tipo",tipo.name)
        })
    }
    private suspend fun escribirFinanzas(ruta: String,datos: JsonObject) {
        val clave = acceso.obtenerClaveReintento(ruta,datos.toString())
        acceso.solicitar(ServicioBackend.FINANZAS,"POST",ruta,datos,clave)
        acceso.confirmarReintento(clave)
    }
    private fun datosReserva(fecha: String,hora: String,motivo: String) = JsonObject().apply {
        addProperty("fecha",conversor.fechaServidor(fecha));addProperty("hora",hora);addProperty("motivo",motivo.trim())
    }
    private fun id(valor: String) = UUID.fromString(valor).toString()
}
