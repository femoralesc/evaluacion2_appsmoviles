package com.example.juntavecinal.finanzas.servicio;
import com.example.juntavecinal.finanzas.model.SolicitudMovimiento;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
@Component
public class GeneradorHuellas {
    private final ObjectMapper conversor;
    public GeneradorHuellas(ObjectMapper conversor) { this.conversor=conversor; }
    public String movimiento(SolicitudMovimiento solicitud) {
        return calcular(List.of("MOVIMIENTO",solicitud.titulo().trim(),solicitud.categoria().trim(),solicitud.montoEnPesos(),solicitud.tipo().name()));
    }
    public String pago(UUID idReserva,long monto) { return calcular(List.of("PAGO",idReserva.toString(),monto)); }
    private String calcular(List<?> datos) {
        try {
            byte[] contenido=conversor.writeValueAsString(datos).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch(NoSuchAlgorithmException error) { throw new IllegalStateException("No se pudo calcular la huella."); }
    }
}
