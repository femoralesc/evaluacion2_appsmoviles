package com.example.juntavecinal_grupox.model

import com.google.gson.annotations.SerializedName

data class FeriadoDto(
    @SerializedName("date") val fecha: String?,
    @SerializedName("localName") val nombreLocal: String?,
    @SerializedName("name") val nombreIngles: String?,
    @SerializedName("countryCode") val pais: String?,
    @SerializedName("global") val nacional: Boolean?,
    @SerializedName("counties") val regiones: List<String>?,
    @SerializedName("types") val tipos: List<String>?
)
