package com.example.juntavecinal_grupox.model
class FalloApi(val estado: Int, val codigo: String, mensaje: String, causa: Throwable? = null) : Exception(mensaje,causa)
