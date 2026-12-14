package com.example.juntavecinal_grupox.model

class Monto private constructor(val valorEnPesos: Long) {
    companion object {
        private val formatoAdmitido = Regex("[0-9]+|[0-9]{1,3}(\\.[0-9]{3})+")

        fun desdeTexto(texto: String): Monto? {
            val monto = texto.trim()
            if (!monto.matches(formatoAdmitido)) return null
            val pesos = monto.replace(".", "").toLongOrNull()?.takeIf { it > 0 } ?: return null
            return Monto(pesos)
        }
    }
}
