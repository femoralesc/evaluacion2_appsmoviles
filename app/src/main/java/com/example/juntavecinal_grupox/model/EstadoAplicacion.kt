package com.example.juntavecinal_grupox.model
import java.math.BigInteger

data class EstadoAplicacion(
    val usuarioActual: Usuario? = null,
    val errorAcceso: String? = null,
    val errorRegistro: String? = null,
    val resultadoRegistro: ResultadoRegistro? = null,
    val registrosVecinos: List<RegistroVecino> = emptyList(),
    val paginaRegistros: Int = 0,
    val hayMasRegistros: Boolean = false,
    val registrosConsultados: Boolean = false,
    val reservas: List<Reserva> = emptyList(),
    val movimientos: List<MovimientoFinanciero> = emptyList(),
    val desplazamientoMes: Int = 0,
    val idReservaEnEdicion: String? = null,
    val avisos: List<Aviso> = emptyList(),
    val resumen: ResumenFinanciero? = null,
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val errorGeneral: String? = null,
    val mensajeExito: String? = null,
    val pagos: Map<String,Boolean?> = emptyMap(),
    val paginaReservas: Int = 0,
    val totalReservas: Long = 0,
    val paginaMovimientos: Int = 0,
    val totalMovimientos: Long = 0,
    val paginaAvisos: Int = 0,
    val totalAvisos: Long = 0,
    val avisosSinLeer: Long = 0,
    val fechaDisponibilidad: String = "",
    val horariosDisponibles: Set<String> = emptySet(),
    val consultandoDisponibilidad: Boolean = false,
    val errorDisponibilidad: String? = null,
    val soloConsulta: Boolean = false,
    val fechaCopiaLocal: Long? = null,
    val avisoAlmacenamiento: String? = null,
    val reservasConsultadas: Boolean = false,
    val avisosConsultados: Boolean = false,
    val estadoFeriados: EstadoFeriados = EstadoFeriados()
) {
    val perfilActivo: RolUsuario get() = usuarioActual?.rol ?: RolUsuario.VECINO
    val totalIngresos: BigInteger get() = resumen?.totalIngresos ?: BigInteger.ZERO
    val totalGastos: BigInteger get() = resumen?.totalGastos ?: BigInteger.ZERO
    val saldo: BigInteger get() = totalIngresos-totalGastos
}
