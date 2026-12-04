package com.example.juntavecinal_grupox.model
import java.math.BigInteger

data class ResumenFinanciero(
    val titulo: String,
    val nombreMes: String,
    val totalIngresos: BigInteger,
    val totalGastos: BigInteger,
    val ingresosPorCategoria: Map<String, BigInteger>,
    val gastosPorCategoria: Map<String, BigInteger>,
    val movimientos: List<MovimientoFinanciero>,
    val puedeVerDetalle: Boolean,
    val puedeRegistrar: Boolean
) {
    val saldo: BigInteger
        get() = totalIngresos - totalGastos
}
