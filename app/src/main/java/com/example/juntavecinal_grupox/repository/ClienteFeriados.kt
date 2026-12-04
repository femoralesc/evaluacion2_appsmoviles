package com.example.juntavecinal_grupox.repository

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ClienteFeriados {
    private const val BASE_URL = "https://date.nager.at/"

    val api: FeriadosApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FeriadosApi::class.java)
    }
}