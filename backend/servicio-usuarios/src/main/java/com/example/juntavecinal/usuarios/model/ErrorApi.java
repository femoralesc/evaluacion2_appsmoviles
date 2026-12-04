package com.example.juntavecinal.usuarios.model;

import java.util.Map;

public record ErrorApi(String codigo, String mensaje, Map<String, String> erroresCampos, String idSeguimiento) {}
