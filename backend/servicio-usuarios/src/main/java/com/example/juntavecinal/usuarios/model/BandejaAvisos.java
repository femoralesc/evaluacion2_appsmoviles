package com.example.juntavecinal.usuarios.model;
import java.util.List;
public record BandejaAvisos(List<AvisoVista> elementos, int pagina, int tamano, long totalElementos, long noLeidos) {}
