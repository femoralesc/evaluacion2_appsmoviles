package com.example.juntavecinal.usuarios.configuracion;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Configuration
@EnableConfigurationProperties({PropiedadesSupabase.class, PropiedadesServiciosInternos.class})
public class ConfiguracionAutenticacion {
    @Bean public RestClient clienteAutenticacion(PropiedadesSupabase propiedades) {
        return RestClient.builder().baseUrl(propiedades.url().toString().replaceAll("/+$", "") + "/auth/v1")
            .defaultHeader("apikey", propiedades.clavePublicable()).requestFactory(crearTransporte()).build();
    }
    @Bean public JwtDecoder decodificadorJwt(PropiedadesSupabase propiedades) {
        String emisor = propiedades.url().toString().replaceAll("/+$", "") + "/auth/v1";
        var decodificador = NimbusJwtDecoder.withJwkSetUri(emisor + "/.well-known/jwks.json")
            .jwsAlgorithm(SignatureAlgorithm.ES256).jwsAlgorithm(SignatureAlgorithm.RS256)
            .restOperations(new RestTemplate(crearTransporte())).build();
        var audiencia = new JwtClaimValidator<List<String>>("aud", valor -> valor != null && valor.contains("authenticated"));
        var vencimiento = new JwtClaimValidator<Instant>("exp", valor -> valor != null);
        var identidad = new JwtClaimValidator<String>("sub", valor -> {
            try { return valor != null && UUID.fromString(valor).toString().equals(valor); }
            catch (IllegalArgumentException error) { return false; }
        });
        decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(emisor), audiencia, vencimiento, identidad));
        return decodificador;
    }
    private JdkClientHttpRequestFactory crearTransporte() {
        var cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build();
        var transporte = new JdkClientHttpRequestFactory(cliente);
        transporte.setReadTimeout(Duration.ofSeconds(10));
        return transporte;
    }
}
