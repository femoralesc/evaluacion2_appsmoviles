package com.example.juntavecinal.reservas.configuracion;
import org.springframework.context.annotation.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import java.net.http.HttpClient;
import java.time.*;
@Configuration
public class ConfiguracionClientes {
    @Bean public Clock reloj() { return Clock.systemUTC(); }
    @Bean public RestClient transporteUsuarios(PropiedadesUsuarios propiedades) {
        var transporte = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
        transporte.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().baseUrl(propiedades.url().toString().replaceAll("/+$", ""))
            .defaultHeader("X-Clave-Servicio", propiedades.claveServicio()).requestFactory(transporte).build();
    }
}
