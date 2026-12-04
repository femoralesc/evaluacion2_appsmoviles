package com.example.juntavecinal.reservas;
import com.example.juntavecinal.reservas.configuracion.PropiedadesUsuarios;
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
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="avisos.entrega.habilitada=false",webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named="RESERVAS_PROBAR_MICROSERVICIOS",matches="true")
class PruebasMicroservicios {
    private static final Properties claves=new Properties();
    @Autowired private ObjectMapper conversor;
    @Autowired private PropiedadesUsuarios propiedades;
    @LocalServerPort private int puerto;
    private final HttpClient cliente=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    @BeforeAll static void preparar() throws Exception {
        try(var lector=Files.newBufferedReader(Path.of("../servicio-usuarios/credenciales-evaluacion.properties"),StandardCharsets.UTF_8)) {
            claves.load(lector);
        }
    }
    @ParameterizedTest(name="Reservas valida el perfil real de {0}")
    @ValueSource(strings={"vecino","directiva","tesoreria"})
    void consultaUsuariosYAplicaLosPermisosReales(String nombreUsuario) throws Exception {
        String contrasena=claves.getProperty("EVALUACION_CONTRASENA_"+nombreUsuario.toUpperCase(Locale.ROOT));
        assertTrue(contrasena!=null && !contrasena.isBlank() && !contrasena.equals("COMPLETAR_LOCALMENTE"),"Falta una contraseña de evaluación.");
        String baseUsuarios=propiedades.url().toString();
        var acceso=enviar("POST",baseUsuarios+"/api/v1/sesiones",null,Map.of("nombreUsuario",nombreUsuario,"contrasena",contrasena));
        assertEquals(200,acceso.statusCode(),"No se pudo iniciar la sesión de prueba.");
        String token=leer(acceso).path("tokenAcceso").asText();
        try {
            String baseReservas="http://localhost:"+puerto;
            var listado=enviar("GET",baseReservas+"/api/v1/reservas",token,null);
            assertEquals(200,listado.statusCode(),"Reservas no pudo validar el perfil con Usuarios.");
            assertTrue(leer(listado).path("elementos").isArray());
            var fecha=LocalDate.now(ZoneId.of("America/Santiago")).plusDays(30);
            var disponibilidad=enviar("GET",baseReservas+"/api/v1/disponibilidad?fecha="+fecha,token,null);
            assertEquals(200,disponibilidad.statusCode());
            assertEquals(6,leer(disponibilidad).path("bloques").size());
            // Estas solicitudes se rechazan y no crean datos remotos.
            var datos=Map.of("fecha","2000-01-01","hora","09:00","motivo","Prueba sin escritura");
            var alta=enviar("POST",baseReservas+"/api/v1/reservas",token,datos);
            assertEquals(nombreUsuario.equals("vecino")?400:403,alta.statusCode());
        } finally {
            assertEquals(204,enviar("DELETE",baseUsuarios+"/api/v1/sesiones/actual",token,null).statusCode(),"No se cerró la sesión temporal.");
        }
    }
    private HttpResponse<String> enviar(String metodo,String ruta,String token,Map<String,String> datos) throws Exception {
        var solicitud=HttpRequest.newBuilder(URI.create(ruta)).timeout(Duration.ofSeconds(20));
        if(token!=null) solicitud.header("Authorization","Bearer "+token);
        if(datos!=null) solicitud.header("Content-Type","application/json")
            .method(metodo,HttpRequest.BodyPublishers.ofString(conversor.writeValueAsString(datos),StandardCharsets.UTF_8));
        else solicitud.method(metodo,HttpRequest.BodyPublishers.noBody());
        return cliente.send(solicitud.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
    private JsonNode leer(HttpResponse<String> respuesta) {
        try { return conversor.readTree(respuesta.body()); }
        catch(RuntimeException error) { throw new AssertionError("Respuesta JSON no válida; contenido omitido para proteger los tokens."); }
    }
}
