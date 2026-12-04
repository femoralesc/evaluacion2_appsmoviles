package com.example.juntavecinal_grupox.model

data class EstadoFeriados(
    val fecha: String = "",
    val consultando: Boolean = false,
    val consultados: Boolean = false,
    val feriados: List<Feriado> = emptyList(),
    val error: String? = null
)
