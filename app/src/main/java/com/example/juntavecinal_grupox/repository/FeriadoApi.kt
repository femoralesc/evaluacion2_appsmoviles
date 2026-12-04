package com.example.juntavecinal_grupox.repository

import com.example.juntavecinal_grupox.model.FeriadoDto
import retrofit2.http.GET
import retrofit2.http.Path

interface FeriadosApi {
    @GET("api/v3/PublicHolidays/{anio}/{codigoPais}")
    suspend fun obtenerFeriados(
        @Path("anio") anio: Int = 2026,
        @Path("codigoPais") codigoPais: String = "CL"
    ): List<FeriadoDto>
}