package com.example.juntavecinal.usuarios.seguridad;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class LimitadorAcceso {
    private static final int LIMITE = 20;
    private static final int MAXIMO_DIRECCIONES = 10000;
    private final Clock reloj;
    private final Map<String, Instant> inicioPorDireccion = new HashMap<>();
    private final Map<String, Integer> intentosPorDireccion = new HashMap<>();
    public LimitadorAcceso(Clock reloj) { this.reloj = reloj; }

    public synchronized boolean permitir(String direccion) {
        Instant ahora = reloj.instant();
        inicioPorDireccion.entrySet().removeIf(entrada -> {
            if (Duration.between(entrada.getValue(), ahora).compareTo(Duration.ofMinutes(1)) >= 0) {
                intentosPorDireccion.remove(entrada.getKey());
                return true;
            }
            return false;
        });
        if (!inicioPorDireccion.containsKey(direccion)) {
            if (inicioPorDireccion.size() >= MAXIMO_DIRECCIONES) return false;
            inicioPorDireccion.put(direccion, ahora);
        }
        int intentos = intentosPorDireccion.getOrDefault(direccion, 0);
        if (intentos >= LIMITE) return false;
        intentosPorDireccion.put(direccion, intentos + 1);
        return true;
    }
}
