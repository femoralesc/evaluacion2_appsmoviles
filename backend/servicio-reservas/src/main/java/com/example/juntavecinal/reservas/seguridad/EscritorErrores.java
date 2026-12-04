package com.example.juntavecinal.reservas.seguridad;

import com.example.juntavecinal.reservas.model.ErrorApi;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Component
public class EscritorErrores {
    private final ObjectMapper conversor;
    public EscritorErrores(ObjectMapper conversor) { this.conversor = conversor; }
    public void escribir(HttpServletResponse respuesta, int estado, String codigo, String mensaje) throws IOException {
        respuesta.setStatus(estado);
        respuesta.setContentType("application/json");
        respuesta.setCharacterEncoding("UTF-8");
        respuesta.setHeader("Cache-Control", "no-store");
        conversor.writeValue(respuesta.getOutputStream(), new ErrorApi(codigo, mensaje, Map.of(), UUID.randomUUID().toString()));
    }
}

