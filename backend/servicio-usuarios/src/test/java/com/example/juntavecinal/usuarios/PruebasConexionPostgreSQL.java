package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.repository.RepositorioPerfiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import javax.sql.DataSource;
import java.net.URI;
import java.net.http.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "USUARIOS_PROBAR_CONEXION_REAL", matches = "true")
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class PruebasConexionPostgreSQL {
    @Autowired private DataSource fuenteDatos;
    @Autowired private RepositorioPerfiles perfiles;
    @LocalServerPort private int puerto;

    @Test void usaLaIdentidadRestringidaYExponeElServicio() throws Exception {
        try (var conexion = fuenteDatos.getConnection();
             var consulta = conexion.prepareStatement(
                 "select current_user, has_schema_privilege(current_user, 'usuarios', 'USAGE'), "
                 + "has_schema_privilege(current_user, 'reservas', 'USAGE'), "
                 + "has_schema_privilege(current_user, 'finanzas', 'USAGE')");
             var resultado = consulta.executeQuery()) {
            assertTrue(resultado.next());
            assertEquals("conexion_usuarios", resultado.getString(1));
            assertTrue(resultado.getBoolean(2));
            assertFalse(resultado.getBoolean(3));
            assertFalse(resultado.getBoolean(4));
        }
        assertNotNull(perfiles.buscarPorNombreUsuario("vecino"));
        var cliente = HttpClient.newHttpClient();
        var salud = cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/actuator/health")).build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(200, salud.statusCode());
        var perfil = cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api/v1/usuarios/actual")).build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(401, perfil.statusCode());
    }
}
