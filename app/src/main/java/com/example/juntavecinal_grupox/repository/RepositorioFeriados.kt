package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.model.Feriado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

class RepositorioFeriados(
    private val api: FeriadosApi = ClienteFeriados.api,
    private val reloj: () -> Long = System::currentTimeMillis
) {
    private data class Copia(val guardadaEn: Long, val feriados: List<Feriado>)
    private val copias = linkedMapOf<Int, Copia>()
    private val candado = Mutex()
    private val vigencia = 24L * 60 * 60 * 1000

    suspend fun obtener(anio: Int, actualizar: Boolean = false): List<Feriado> = candado.withLock {
        require(anio in 1900..9998)
        val ahora = reloj()
        copias[anio]?.let {
            if(!actualizar && ahora >= it.guardadaEn && ahora - it.guardadaEn <= vigencia) return@withLock it.feriados
        }
        try {
            val respuesta = api.obtenerFeriados(anio, "CL")
            check(respuesta.size <= 400 && respuesta.all { !it.tipos.isNullOrEmpty() })
            val feriados = respuesta.filter { "Public" in it.tipos.orEmpty() }.map {
                val fecha = LocalDate.parse(requireNotNull(it.fecha))
                val nombre = (it.nombreLocal?.takeIf(String::isNotBlank) ?: it.nombreIngles).orEmpty().trim()
                val nacional = requireNotNull(it.nacional)
                val regiones = it.regiones.orEmpty()
                check(fecha.year == anio && it.pais == "CL" && nombre.isNotEmpty() && nombre.length <= 300)
                check(nacional || (regiones.isNotEmpty() && regiones.all { region -> Regex("CL-[A-Z0-9]{1,3}").matches(region) }))
                Feriado(fecha, nombre, nacional, regiones)
            }.distinct().sortedBy { it.fecha }
            copias.remove(anio)
            copias[anio] = Copia(ahora, feriados)
            while(copias.size > 3) copias.remove(copias.keys.first())
            feriados
        } catch(error: CancellationException) { throw error }
        catch(error: Exception) {
            throw IllegalStateException("No se pudieron consultar los feriados. Puedes reintentar o continuar con tu solicitud.", error)
        }
    }
}
