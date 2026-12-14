package com.example.juntavecinal_grupox.repository

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object ClienteFeriados {
    private const val DIRECCION_BASE = "https://date.nager.at/"

    val api: FeriadosApi by lazy { crearApi() }

    fun crearApi(direccion: String = DIRECCION_BASE): FeriadosApi {
        // Este cliente externo no recibe tokens ni claves de los microservicios.
        val cliente = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).build()
        return Retrofit.Builder()
            .baseUrl(direccion).client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(FeriadosApi::class.java)
    }
}
