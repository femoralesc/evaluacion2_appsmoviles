package com.example.juntavecinal.usuarios.model;

public enum TipoEventoAviso {
    RESERVA_SOLICITADA, RESERVA_EDITADA, RESERVA_CANCELADA, RESERVA_APROBADA,
    RESERVA_RECHAZADA, PAGO_REGISTRADO, MOVIMIENTO_REGISTRADO;

    public String obtenerOrigen() { return name().startsWith("RESERVA_") ? "RESERVAS" : "FINANZAS"; }
}
