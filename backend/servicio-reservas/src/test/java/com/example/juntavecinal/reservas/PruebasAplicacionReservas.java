package com.example.juntavecinal.reservas;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties="avisos.entrega.habilitada=false",webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "RESERVAS_PROBAR_CONEXION_REAL", matches = "true")
class PruebasAplicacionReservas {

	@LocalServerPort
	private int puerto;

	@Test
	void exponeEstadoDeSalud() throws Exception {
		var cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		var solicitud = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + puerto + "/actuator/health"))
				.timeout(Duration.ofSeconds(10))
				.GET()
				.build();
		var respuesta = cliente.send(solicitud, HttpResponse.BodyHandlers.ofString());

		assertEquals(200, respuesta.statusCode());
		assertTrue(respuesta.body().contains("\"status\":\"UP\""));
	}

}
