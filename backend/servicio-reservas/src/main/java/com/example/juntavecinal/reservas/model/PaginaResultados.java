package com.example.juntavecinal.reservas.model;
import java.util.List;
public record PaginaResultados<T>(List<T> elementos, int pagina, int tamano, long totalElementos) {}
