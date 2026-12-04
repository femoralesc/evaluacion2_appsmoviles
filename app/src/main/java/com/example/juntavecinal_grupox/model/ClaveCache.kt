package com.example.juntavecinal_grupox.model

data class ClaveCache(val entorno: String, val usuario: String, val rol: RolUsuario, val recurso: String) {
    fun identificadorCifrado() = "$entorno|$usuario|${rol.name}|$recurso"
}
