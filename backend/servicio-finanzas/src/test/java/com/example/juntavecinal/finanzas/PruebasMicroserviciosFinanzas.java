package com.example.juntavecinal.finanzas;

import com.example.juntavecinal.finanzas.configuracion.PropiedadesUsuarios;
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

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties={"server.address=127.0.0.1","avisos.entrega.habilitada=false"})
@EnabledIfEnvironmentVariable(named="FINANZAS_PROBAR_MICROSERVICIOS",matches="true")
class PruebasMicroserviciosFinanzas {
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
    @ParameterizedTest(name="Finanzas valida las dependencias reales para {0}")
    @ValueSource(strings={"vecino","directiva","tesoreria"})
    void validaSesionPermisosYConsultaReservasReales(String nombreUsuario) throws Exception {
        String contrasena=claves.getProperty("EVALUACION_CONTRASENA_"+nombreUsuario.toUpperCase(Locale.ROOT));
        assertTrue(contrasena!=null && !contrasena.isBlank() && !contrasena.equals("COMPLETAR_LOCALMENTE"),"Falta una contraseña de evaluación.");
        String baseUsuarios=propiedades.url().toString();
        var acceso=enviar("POST",baseUsuarios+"/api/v1/sesiones",null,
            Map.of("nombreUsuario",nombreUsuario,"contrasena",contrasena));
        assertEquals(200,acceso.statusCode(),"No se pudo iniciar la sesión de prueba.");
        String token=leer(acceso).path("tokenAcceso").asText();
        try {
            String base="http://127.0.0.1:"+puerto;
            String mes=YearMonth.now(ZoneId.of("America/Santiago")).toString();
            var resumen=enviar("GET",base+"/api/v1/finanzas/resumen?mes="+mes,token,null);
            assertEquals(200,resumen.statusCode(),"Finanzas no pudo consultar el perfil real en Usuarios.");
            var contenido=leer(resumen);
            assertTrue(contenido.path("totalIngresos").isIntegralNumber());
            assertFalse(contenido.has("movimientos"));
            assertFalse(contenido.has("idRegistrador"));
            assertEquals(!nombreUsuario.equals("vecino"),contenido.path("puedeVerDetalle").asBoolean());
            assertEquals(nombreUsuario.equals("tesoreria"),contenido.path("puedeRegistrar").asBoolean());

            var listado=enviar("GET",base+"/api/v1/movimientos?mes="+mes,token,null);
            assertEquals(nombreUsuario.equals("vecino")?403:200,listado.statusCode());
            if(listado.statusCode()==200) assertTrue(leer(listado).path("elementos").isArray());

            // Solo se envían escrituras que deben rechazarse: no se crean datos remotos.
            var movimiento=Map.<String,Object>of("titulo","Prueba sin escritura","categoria","Pruebas",
                "montoEnPesos",15000,"tipo","GASTO");
            if(!nombreUsuario.equals("tesoreria")) {
                assertEquals(403,enviar("POST",base+"/api/v1/movimientos",token,movimiento).statusCode());
            } else {
                var invalido=new HashMap<>(movimiento);
                invalido.put("montoEnPesos",0);
                assertEquals(400,enviar("POST",base+"/api/v1/movimientos",token,invalido).statusCode());
            }
            UUID inexistente=UUID.randomUUID();
            var estadoPago=enviar("GET",base+"/api/v1/reservas/"+inexistente+"/pago",token,null);
            assertEquals(404,estadoPago.statusCode(),"La consulta interna de Finanzas a Reservas no funcionó.");
            var pago=enviar("POST",base+"/api/v1/reservas/"+inexistente+"/pago",token,Map.of("montoEnPesos",15000));
            assertEquals(nombreUsuario.equals("tesoreria")?404:403,pago.statusCode());
        } finally {
            assertEquals(204,enviar("DELETE",baseUsuarios+"/api/v1/sesiones/actual",token,null).statusCode(),"No se cerró la sesión temporal.");
        }
    }
    private HttpResponse<String> enviar(String metodo,String ruta,String token,Map<String,?> datos) throws Exception {
        var solicitud=HttpRequest.newBuilder(URI.create(ruta)).timeout(Duration.ofSeconds(20));
        if(token!=null) solicitud.header("Authorization","Bearer "+token);
        if(datos!=null) solicitud.header("Content-Type","application/json").header("Idempotency-Key",UUID.randomUUID().toString())
            .method(metodo,HttpRequest.BodyPublishers.ofString(conversor.writeValueAsString(datos),StandardCharsets.UTF_8));
        else solicitud.method(metodo,HttpRequest.BodyPublishers.noBody());
        return cliente.send(solicitud.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
    private JsonNode leer(HttpResponse<String> respuesta) {
        try { return conversor.readTree(respuesta.body()); }
        catch(RuntimeException error) { throw new AssertionError("Respuesta JSON no válida; contenido omitido para proteger los tokens."); }
    }
}
