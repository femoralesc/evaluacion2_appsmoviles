package com.example.juntavecinal_grupox.model

class SesionGuardada(val identidad: String, val sesion: SesionRemota, val validadaEn: Long) {
    override fun toString() = "SesionGuardada[credenciales omitidas]"
}
