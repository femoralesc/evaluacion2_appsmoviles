package com.example.juntavecinal.reservas.model;

import java.util.Map;

public record ErrorApi(String codigo, String mensaje, Map<String, String> erroresCampos, String idSeguimiento) {}

