package com.example.juntavecinal.reservas.configuracion;
import com.example.juntavecinal.reservas.seguridad.*;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {
    @Bean @Order(1)
    public SecurityFilterChain seguridadInterna(HttpSecurity seguridad, PropiedadesServiciosInternos propiedades, EscritorErrores errores) throws Exception {
        return seguridad.securityMatcher("/interno/**").csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).requestCache(cache -> cache.disable())
            .authorizeHttpRequests(rutas -> rutas.requestMatchers(HttpMethod.GET, "/interno/v1/reservas/*").hasAuthority("SERVICIO_INTERNO").anyRequest().denyAll())
            .exceptionHandling(excepciones -> excepciones
                .authenticationEntryPoint((solicitud, respuesta, error) -> errores.escribir(respuesta, 401, "SERVICIO_NO_AUTORIZADO", "El servicio no está autorizado."))
                .accessDeniedHandler((solicitud, respuesta, error) -> errores.escribir(respuesta, 403, "ACCESO_DENEGADO", "No tienes permiso para esta acción.")))
            .addFilterBefore(new FiltroServicioInterno(propiedades, errores), AnonymousAuthenticationFilter.class).build();
    }
    @Bean @Order(2)
    public SecurityFilterChain seguridadPublica(HttpSecurity seguridad, EscritorErrores errores) throws Exception {
        return seguridad.csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).requestCache(cache -> cache.disable())
            .authorizeHttpRequests(rutas -> rutas.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                .requestMatchers("/api/v1/**").authenticated().anyRequest().denyAll())
            .oauth2ResourceServer(recurso -> recurso.jwt(Customizer.withDefaults())
                .authenticationEntryPoint((solicitud, respuesta, error) -> errores.escribir(respuesta, 401, "SESION_INVALIDA", "Inicia sesión para continuar.")))
            .exceptionHandling(excepciones -> excepciones
                .authenticationEntryPoint((solicitud, respuesta, error) -> errores.escribir(respuesta, 401, "SESION_INVALIDA", "Inicia sesión para continuar."))
                .accessDeniedHandler((solicitud, respuesta, error) -> errores.escribir(respuesta, 403, "ACCESO_DENEGADO", "No tienes permiso para esta acción.")))
            .build();
    }
}
