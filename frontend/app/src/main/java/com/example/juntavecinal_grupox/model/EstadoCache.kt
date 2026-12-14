package com.example.juntavecinal_grupox.model

data class EstadoCache(
    val perfilVerificado: Boolean = false,
    val recursosGuardados: Map<String,Long> = emptyMap(),
    val avisoAlmacenamiento: String? = null
) {
    val soloConsulta: Boolean get() = !perfilVerificado || recursosGuardados.isNotEmpty()
    val fechaGuardada: Long? get() = recursosGuardados.values.minOrNull()
}
