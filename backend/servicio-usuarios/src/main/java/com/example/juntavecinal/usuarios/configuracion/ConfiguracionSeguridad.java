package com.example.juntavecinal.usuarios.configuracion;

import com.example.juntavecinal.usuarios.seguridad.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import java.time.Clock;

@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {
    @Bean public LimitadorAcceso limitadorAcceso() { return new LimitadorAcceso(Clock.systemUTC()); }

    @Bean @Order(1)
    public SecurityFilterChain seguridadInterna(HttpSecurity seguridad, PropiedadesServiciosInternos propiedades, EscritorErrores errores) throws Exception {
        return seguridad.securityMatcher("/interno/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(cache -> cache.disable())
            .authorizeHttpRequests(rutas -> rutas
                .requestMatchers(HttpMethod.GET, "/interno/v1/usuarios/*/autorizacion").hasAuthority("SERVICIO_INTERNO")
                .requestMatchers(HttpMethod.POST, "/interno/v1/avisos").hasAuthority("SERVICIO_INTERNO")
                .anyRequest().denyAll())
            .exceptionHandling(excepciones -> excepciones
                .authenticationEntryPoint((solicitud, respuesta, error) -> errores.escribir(respuesta, 401, "SERVICIO_NO_AUTORIZADO", "El servicio no está autorizado."))
                .accessDeniedHandler((solicitud, respuesta, error) -> errores.escribir(respuesta, 403, "ACCESO_DENEGADO", "No tienes permiso para esta acción.")))
            .addFilterBefore(new FiltroServicioInterno(propiedades, errores), AnonymousAuthenticationFilter.class)
            .build();
    }

    @Bean @Order(2)
    public SecurityFilterChain seguridadPublica(HttpSecurity seguridad, EscritorErrores errores, LimitadorAcceso limitador) throws Exception {
        return seguridad
            // La API solo acepta tokens en cabeceras; no utiliza cookies de sesión.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(cache -> cache.disable())
            .authorizeHttpRequests(rutas -> rutas
                .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/sesiones", "/api/v1/sesiones/renovaciones").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/registros").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/registros").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/v1/registros/*/decision").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/actual").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/avisos").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/v1/avisos/*/lectura", "/api/v1/avisos/lectura").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/sesiones/actual").authenticated()
                .anyRequest().denyAll())
            .oauth2ResourceServer(recurso -> recurso.jwt(Customizer.withDefaults())
                .authenticationEntryPoint((solicitud, respuesta, error) -> errores.escribir(respuesta, 401, "SESION_INVALIDA", "Inicia sesión para continuar.")))
            .exceptionHandling(excepciones -> excepciones
                .authenticationEntryPoint((solicitud, respuesta, error) -> errores.escribir(respuesta, 401, "SESION_INVALIDA", "Inicia sesión para continuar."))
                .accessDeniedHandler((solicitud, respuesta, error) -> errores.escribir(respuesta, 403, "ACCESO_DENEGADO", "No tienes permiso para esta acción.")))
            .addFilterBefore(new FiltroLimiteAcceso(limitador, errores), BearerTokenAuthenticationFilter.class)
            .build();
    }
}
