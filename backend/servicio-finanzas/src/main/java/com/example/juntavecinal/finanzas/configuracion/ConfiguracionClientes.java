package com.example.juntavecinal.finanzas.configuracion;
import org.springframework.context.annotation.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import java.net.http.HttpClient;
import java.time.*;
@Configuration
public class ConfiguracionClientes {
    @Bean public Clock reloj() { return Clock.systemUTC(); }
    @Bean public RestClient transporteUsuarios(PropiedadesUsuarios propiedades) { return crear(propiedades.url().toString(),propiedades.claveServicio()); }
    @Bean public RestClient transporteReservas(PropiedadesReservas propiedades) { return crear(propiedades.url().toString(),propiedades.claveServicio()); }
    private RestClient crear(String direccion,String clave) {
        var transporte=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build());
        transporte.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().baseUrl(direccion.replaceAll("/+$","")).defaultHeader("X-Clave-Servicio",clave).requestFactory(transporte).build();
    }
}
