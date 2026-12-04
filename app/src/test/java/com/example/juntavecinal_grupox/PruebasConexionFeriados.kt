package com.example.juntavecinal_grupox

import com.example.juntavecinal_grupox.repository.RepositorioFeriados
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PruebasConexionFeriados {
    @Test fun consultaChileEnElAnioActualYElSiguiente() = runBlocking {
        assumeTrue("Activa ANDROID_PROBAR_API_FERIADOS para consultar el proveedor real.",System.getenv("ANDROID_PROBAR_API_FERIADOS")=="true")
        val actual=LocalDate.now(ZoneId.of("America/Santiago")).year
        val repositorio=RepositorioFeriados()
        for(anio in actual..actual+1) {
            val respuesta=repositorio.obtener(anio)
            assertTrue(respuesta.isNotEmpty());assertTrue(respuesta.all { it.fecha.year==anio && it.nombre.isNotBlank() })
            assertTrue(respuesta.any { it.nacional })
        }
    }
}
