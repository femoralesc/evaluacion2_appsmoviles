package com.example.juntavecinal_grupox.model

enum class EstadoRegistro { CONFIRMAR_CORREO, PENDIENTE, APROBADA, RECHAZADA }

data class ResultadoRegistro(val estado: EstadoRegistro, val mensaje: String, val nombreUsuario: String?)

data class RegistroVecino(
    val idUsuario: String,
    val nombreUsuario: String,
    val nombre: String,
    val correo: String,
    val creadoEn: String,
    val version: Long
)

data class PaginaRegistros(val elementos: List<RegistroVecino>, val pagina: Int, val hayMas: Boolean)
