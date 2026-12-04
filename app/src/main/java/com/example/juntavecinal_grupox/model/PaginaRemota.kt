package com.example.juntavecinal_grupox.model
data class PaginaRemota<T>(val elementos: List<T>, val pagina: Int, val totalElementos: Long, val noLeidos: Long = 0)
