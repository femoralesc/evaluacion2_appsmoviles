package com.example.juntavecinal_grupox.repository

class PoliticaCache {
    val duracionMaxima = 24L * 60 * 60 * 1000
    fun vigente(fecha: Long, ahora: Long) = fecha > 0 && ahora >= fecha && ahora-fecha <= duracionMaxima
    fun permiteRecurso(recurso: String): Boolean {
        val partes=recurso.split('|',limit=2)
        if(partes.size!=2) return false
        val ruta=partes[1]
        return (partes[0]=="RESERVAS" && ruta.startsWith("/api/v1/reservas?")) ||
            (partes[0]=="USUARIOS" && ruta.startsWith("/api/v1/avisos?")) ||
            (partes[0]=="FINANZAS" && (ruta.startsWith("/api/v1/movimientos?") || ruta.startsWith("/api/v1/finanzas/resumen?") ||
                Regex("/api/v1/reservas/[0-9a-fA-F-]{36}/pago").matches(ruta)))
    }
}
