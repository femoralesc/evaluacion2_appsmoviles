package com.example.juntavecinal.usuarios;

import com.example.juntavecinal.usuarios.configuracion.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.security.oauth2.jwt.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PruebasValidacionJwt {
    private static HttpServer servidor;
    private static ECKey clave;
    private static String emisor;
    private static JwtDecoder decodificador;
    @BeforeAll static void preparar() throws Exception {
        clave = new ECKeyGenerator(Curve.P_256).keyID("firma-prueba").generate();
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/auth/v1/.well-known/jwks.json", intercambio -> {
            byte[] cuerpo = new JWKSet(clave.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set("Content-Type", "application/json");
            intercambio.sendResponseHeaders(200, cuerpo.length);
            try (var salida = intercambio.getResponseBody()) { salida.write(cuerpo); }
        });
        servidor.start();
        String direccion = "http://127.0.0.1:" + servidor.getAddress().getPort();
        emisor = direccion + "/auth/v1";
        // Solo este servidor de pruebas usa HTTP local; la configuración real exige HTTPS.
        decodificador = new ConfiguracionAutenticacion().decodificadorJwt(
            new PropiedadesSupabase(URI.create(direccion), "publicable-prueba"));
    }
    @AfterAll static void cerrar() { if (servidor != null) servidor.stop(0); }

    private String firmar(String origen, String audiencia, Instant vencimiento, String identidad, ECKey firma) throws Exception {
        var declaraciones = new JWTClaimsSet.Builder().issuer(origen).audience(audiencia).subject(identidad)
            .issueTime(Date.from(Instant.now())).claim("role", "authenticated");
        if (vencimiento != null) declaraciones.expirationTime(Date.from(vencimiento));
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("firma-prueba").build(), declaraciones.build());
        token.sign(new ECDSASigner(firma));
        return token.serialize();
    }
    @Test void aceptaTokenConFirmaEmisorAudienciaYVencimientoValidos() throws Exception {
        String id = UUID.randomUUID().toString();
        assertEquals(id, decodificador.decode(firmar(emisor, "authenticated", Instant.now().plusSeconds(300), id, clave)).getSubject());
    }
    @Test void rechazaOtroEmisor() throws Exception {
        String token = firmar("https://otro.example.invalid/auth/v1", "authenticated", Instant.now().plusSeconds(300), UUID.randomUUID().toString(), clave);
        assertThrows(JwtException.class, () -> decodificador.decode(token));
    }
    @Test void rechazaOtraAudiencia() throws Exception {
        String token = firmar(emisor, "administracion", Instant.now().plusSeconds(300), UUID.randomUUID().toString(), clave);
        assertThrows(JwtException.class, () -> decodificador.decode(token));
    }
    @Test void rechazaTokenVencido() throws Exception {
        String token = firmar(emisor, "authenticated", Instant.now().minusSeconds(300), UUID.randomUUID().toString(), clave);
        assertThrows(JwtException.class, () -> decodificador.decode(token));
    }
    @Test void exigeVencimiento() throws Exception {
        String token = firmar(emisor, "authenticated", null, UUID.randomUUID().toString(), clave);
        assertThrows(JwtException.class, () -> decodificador.decode(token));
    }
    @Test void exigeIdentidadUuid() throws Exception {
        String token = firmar(emisor, "authenticated", Instant.now().plusSeconds(300), "vecino", clave);
        assertThrows(JwtException.class, () -> decodificador.decode(token));
    }
    @Test void rechazaFirmaDeOtraClave() throws Exception {
        String token = firmar(emisor, "authenticated", Instant.now().plusSeconds(300), UUID.randomUUID().toString(),
            new ECKeyGenerator(Curve.P_256).generate());
        assertThrows(JwtException.class, () -> decodificador.decode(token));
    }
    @Test void rechazaAlgoritmosSimetricos() throws Exception {
        var token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),
            new JWTClaimsSet.Builder().issuer(emisor).subject(UUID.randomUUID().toString()).audience("authenticated")
                .expirationTime(Date.from(Instant.now().plusSeconds(300))).build());
        token.sign(new MACSigner(new byte[32]));
        assertThrows(JwtException.class, () -> decodificador.decode(token.serialize()));
    }
    @Test void configuracionRechazaUrlsQueFiltrarianCredenciales() {
        assertFalse(new PropiedadesSupabase(URI.create("http://proveedor.example"), "clave").isUrlSegura());
        assertFalse(new PropiedadesSupabase(URI.create("https://usuario:clave@proveedor.example"), "clave").isUrlSegura());
        assertFalse(new PropiedadesSupabase(URI.create("https://proveedor.example/otra-ruta"), "clave").isUrlSegura());
        assertTrue(new PropiedadesSupabase(URI.create("https://proveedor.example"), "clave").isUrlSegura());
    }
}
