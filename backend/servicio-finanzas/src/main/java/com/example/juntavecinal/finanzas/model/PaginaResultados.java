package com.example.juntavecinal.finanzas.model;
import java.util.List;
public record PaginaResultados<T>(List<T> elementos, int pagina, int tamano, long totalElementos) {}
