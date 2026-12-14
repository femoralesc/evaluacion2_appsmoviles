package com.example.juntavecinal.usuarios;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "USUARIOS_PROBAR_SESIONES_REALES", matches = "true")
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class PruebasSesionesSupabase {
    private static final Properties claves = new Properties();
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    @Autowired private ObjectMapper conversor;
    @LocalServerPort private int puerto;

    @BeforeAll static void cargarClavesPrivadas() throws Exception {
        try (var lector = Files.newBufferedReader(Path.of("credenciales-evaluacion.properties"), StandardCharsets.UTF_8)) {
            claves.load(lector);
        }
        for (String rol : List.of("VECINO", "DIRECTIVA", "TESORERIA")) {
            String valor = claves.getProperty("EVALUACION_CONTRASENA_" + rol);
            assertTrue(valor != null && !valor.isBlank() && !valor.equals("COMPLETAR_LOCALMENTE"),
                "Completa la contraseña de " + rol + " en el archivo privado de evaluación.");
        }
    }

    @ParameterizedTest(name = "Sesión real de {0}")
    @ValueSource(strings = {"vecino", "directiva", "tesoreria"})
    void iniciaConsultaRenuevaYCierraLaSesion(String nombreUsuario) throws Exception {
        String rol = nombreUsuario.toUpperCase(Locale.ROOT);
        var acceso = enviar("POST", "/api/v1/sesiones", null,
            Map.of("nombreUsuario", nombreUsuario, "contrasena", claves.getProperty("EVALUACION_CONTRASENA_" + rol)));
        assertEquals(200, acceso.statusCode(), "El inicio de sesión real fue rechazado para " + nombreUsuario);
        var sesion = leerRespuesta(acceso);
        String tokenAcceso = sesion.path("tokenAcceso").asText();
        String tokenRenovacion = sesion.path("tokenRenovacion").asText();
        assertFalse(tokenAcceso.isBlank(), "Falta el token de acceso.");
        assertFalse(tokenRenovacion.isBlank(), "Falta el token de renovación.");
        try {
            assertEquals(rol, sesion.path("perfil").path("rol").asText());
            assertEquals(nombreUsuario, sesion.path("perfil").path("nombreUsuario").asText());
            var consulta = enviar("GET", "/api/v1/usuarios/actual", tokenAcceso, null);
            assertEquals(200, consulta.statusCode());
            var perfil = leerRespuesta(consulta);
            assertEquals(rol, perfil.path("rol").asText());
            assertFalse(perfil.has("correoAutenticacion"), "El perfil público no debe revelar el correo.");

            var renovacion = enviar("POST", "/api/v1/sesiones/renovaciones", null, Map.of("tokenRenovacion", tokenRenovacion));
            assertEquals(200, renovacion.statusCode(), "Falló la renovación real.");
            var renovada = leerRespuesta(renovacion);
            assertFalse(renovada.path("tokenAcceso").asText().isBlank());
            assertFalse(renovada.path("tokenRenovacion").asText().isBlank());
            tokenAcceso = renovada.path("tokenAcceso").asText();
            tokenRenovacion = renovada.path("tokenRenovacion").asText();
            assertEquals(rol, renovada.path("perfil").path("rol").asText());
        } finally {
            var cierre = enviar("DELETE", "/api/v1/sesiones/actual", tokenAcceso, null);
            assertEquals(204, cierre.statusCode(), "No se pudo cerrar la sesión de prueba.");
        }
        var sesionCerrada = enviar("POST", "/api/v1/sesiones/renovaciones", null, Map.of("tokenRenovacion", tokenRenovacion));
        assertEquals(401, sesionCerrada.statusCode(), "La sesión cerrada no debe poder renovarse.");
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token, Map<String, String> datos) throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta)).timeout(Duration.ofSeconds(20));
        if (token != null) solicitud.header("Authorization", "Bearer " + token);
        if (datos != null) {
            solicitud.header("Content-Type", "application/json");
            solicitud.method(metodo, HttpRequest.BodyPublishers.ofString(conversor.writeValueAsString(datos), StandardCharsets.UTF_8));
        } else solicitud.method(metodo, HttpRequest.BodyPublishers.noBody());
        return cliente.send(solicitud.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
    private JsonNode leerRespuesta(HttpResponse<String> respuesta) {
        try { return conversor.readTree(respuesta.body()); }
        catch (RuntimeException error) { throw new AssertionError("El servicio no devolvió JSON válido; se omite su contenido para proteger los tokens."); }
    }
}
