package com.example.juntavecinal.reservas.model;
import java.time.LocalDate;
import java.util.List;
public record DisponibilidadReserva(LocalDate fecha, List<BloqueDisponible> bloques) {}
