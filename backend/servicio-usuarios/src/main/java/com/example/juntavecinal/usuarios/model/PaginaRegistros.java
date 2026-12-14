package com.example.juntavecinal.usuarios.model;

import java.util.List;

public record PaginaRegistros(List<RegistroVecino> elementos, int pagina, boolean hayMas) {}
