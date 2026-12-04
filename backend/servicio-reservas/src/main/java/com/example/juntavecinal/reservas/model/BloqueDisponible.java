package com.example.juntavecinal.reservas.model;
import java.time.LocalTime;
public record BloqueDisponible(@com.fasterxml.jackson.annotation.JsonFormat(pattern = "HH:mm") LocalTime hora, boolean disponible) {}
