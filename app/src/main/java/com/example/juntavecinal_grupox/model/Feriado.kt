package com.example.juntavecinal_grupox.model

import java.time.LocalDate

data class Feriado(val fecha: LocalDate, val nombre: String, val nacional: Boolean, val regiones: List<String>)
