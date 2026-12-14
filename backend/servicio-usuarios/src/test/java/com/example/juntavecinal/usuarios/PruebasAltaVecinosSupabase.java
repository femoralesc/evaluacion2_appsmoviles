package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.configuracion.PropiedadesSupabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

// Prueba optativa: crea DOS cuentas ficticias persistentes y deja sus claves solo en una carpeta ignorada.
// No ejecutar contra un proyecto de producción. No necesita clave administrativa ni confirma correos reales.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "USUARIOS_PROBAR_ALTA_EVALUACION", matches = "true")
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class PruebasAltaVecinosSupabase {
    @LocalServerPort private int puerto;
    @Autowired private ObjectMapper conversor;
    @Autowired private JdbcTemplate base;
    @Autowired private PropiedadesSupabase supabase;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Test void registraBloqueaApruebaYRechazaConAuthHttpYPostgresqlReales() throws Exception {
        var secretos = new Properties();
        try(var lector = Files.newBufferedReader(Path.of("credenciales-evaluacion.properties"), StandardCharsets.UTF_8)) { secretos.load(lector); }
        var accesoDirectiva = enviar("POST", "/api/v1/sesiones", null,
            Map.of("nombreUsuario", "directiva", "contrasena", secretos.getProperty("EVALUACION_CONTRASENA_DIRECTIVA")), 200);
        String tokenDirectiva = accesoDirectiva.path("tokenAcceso").asText();
        var cuentas = new Properties();
        var sufijo = UUID.randomUUID().toString().substring(0, 8);
        for(String caso : List.of("aprobado", "rechazado")) {
            cuentas.setProperty(caso + ".usuario", "registro." + caso + "." + sufijo);
            cuentas.setProperty(caso + ".correo", "registro." + caso + "." + sufijo + "@example.com");
            cuentas.setProperty(caso + ".contrasena", UUID.randomUUID() + "-Aa1!");
        }
        var carpeta = Path.of("..", "..", ".ejecucion-local").toAbsolutePath().normalize();
        Files.createDirectories(carpeta);
        try(var escritor = Files.newBufferedWriter(carpeta.resolve("cuentas-registro-" + sufijo + ".properties"), StandardCharsets.UTF_8)) {
            cuentas.store(escritor, "Cuentas ficticias de prueba. Contraseñas privadas: no publicar.");
        }
        try {
            for(String caso : List.of("aprobado", "rechazado")) {
                String usuario = cuentas.getProperty(caso + ".usuario");
                String correo = cuentas.getProperty(caso + ".correo");
                String contrasena = cuentas.getProperty(caso + ".contrasena");
                var formulario = Map.of("nombre", "Vecino de prueba " + caso, "nombreUsuario", usuario, "correo", correo, "contrasena", contrasena);
                var registro = enviar("POST", "/api/v1/registros", null, formulario, 200);
                assertEquals("PENDIENTE", registro.path("estado").asText(), "El proyecto debe tener signup habilitado y Confirm email desactivado.");
                assertFalse(registro.has("tokenAcceso"));
                var intento = enviar("POST", "/api/v1/sesiones", null, Map.of("nombreUsuario", usuario, "contrasena", contrasena), 403);
                assertEquals("CUENTA_PENDIENTE", intento.path("codigo").asText());
                enviar("POST", "/api/v1/sesiones", null, Map.of("nombreUsuario", usuario, "contrasena", "incorrecta"), 401);
                var fila = base.queryForMap("select id_usuario,version,activo from usuarios.perfiles where nombre_usuario=?", usuario);
                var id = (UUID)fila.get("id_usuario");
                assertEquals(false, fila.get("activo"));
                // Tener un JWT válido obtenido directamente de Auth tampoco habilita los recursos de la aplicación.
                String tokenPendiente = accesoAuth(correo, contrasena);
                try {
                    enviar("GET", "/api/v1/usuarios/actual", tokenPendiente, null, 403);
                    enviar("GET", "/api/v1/registros", tokenPendiente, null, 403);
                    enviar("PATCH", "/api/v1/registros/" + id + "/decision", tokenPendiente,
                        Map.of("estado", "APROBADA", "version", 0), 403);
                } finally { enviar("DELETE", "/api/v1/sesiones/actual", tokenPendiente, null, 204); }
                assertTrue(enviar("GET", "/api/v1/registros", tokenDirectiva, null, 200).path("elementos").isArray());
                String estado = caso.equals("aprobado") ? "APROBADA" : "RECHAZADA";
                var decision = Map.of("estado", estado, "version", 0, "motivo", "Prueba de revisión de residencia");
                enviar("PATCH", "/api/v1/registros/" + id + "/decision", tokenDirectiva, decision, 200);
                enviar("PATCH", "/api/v1/registros/" + id + "/decision", tokenDirectiva, decision, 409);
                var revision = base.queryForMap("select estado_registro,activo,rol,revisado_por,revisado_en,version from usuarios.perfiles where id_usuario=?", id);
                assertEquals(estado, revision.get("estado_registro"));
                assertEquals("VECINO", revision.get("rol"));
                assertEquals(caso.equals("aprobado"), revision.get("activo"));
                assertEquals(UUID.fromString(accesoDirectiva.path("perfil").path("idUsuario").asText()), revision.get("revisado_por"));
                assertNotNull(revision.get("revisado_en"));
                assertEquals(1L, ((Number)revision.get("version")).longValue());
                if(caso.equals("aprobado")) {
                    var sesion = enviar("POST", "/api/v1/sesiones", null, Map.of("nombreUsuario", usuario, "contrasena", contrasena), 200);
                    assertEquals("VECINO", sesion.path("perfil").path("rol").asText());
                    enviar("DELETE", "/api/v1/sesiones/actual", sesion.path("tokenAcceso").asText(), null, 204);
                } else {
                    assertEquals("CUENTA_RECHAZADA", enviar("POST", "/api/v1/sesiones", null,
                        Map.of("nombreUsuario", usuario, "contrasena", contrasena), 403).path("codigo").asText());
                }
                assertEquals(estado, enviar("POST", "/api/v1/registros", null, formulario, 200).path("estado").asText());
            }
        } finally { enviar("DELETE", "/api/v1/sesiones/actual", tokenDirectiva, null, 204); }
    }

    private String accesoAuth(String correo, String contrasena) throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create(supabase.url() + "/auth/v1/token?grant_type=password"))
            .timeout(Duration.ofSeconds(20)).header("apikey", supabase.clavePublicable()).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(conversor.writeValueAsString(Map.of("email", correo, "password", contrasena)))).build();
        var respuesta = cliente.send(solicitud, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode(), "Auth rechazó las credenciales de prueba; cuerpo omitido.");
        return conversor.readTree(respuesta.body()).path("access_token").asText();
    }

    private JsonNode enviar(String metodo, String ruta, String token, Map<String, ?> datos, int esperado) throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + ruta)).timeout(Duration.ofSeconds(25));
        if(token != null) solicitud.header("Authorization", "Bearer " + token);
        if(datos == null) solicitud.method(metodo, HttpRequest.BodyPublishers.noBody());
        else solicitud.header("Content-Type", "application/json").method(metodo, HttpRequest.BodyPublishers.ofString(conversor.writeValueAsString(datos)));
        var respuesta = cliente.send(solicitud.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(esperado, respuesta.statusCode(), metodo + " " + ruta + ": cuerpo omitido para proteger credenciales.");
        return respuesta.body().isBlank() ? conversor.createObjectNode() : conversor.readTree(respuesta.body());
    }
}
