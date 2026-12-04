package com.example.juntavecinal.finanzas.configuracion;
import com.example.juntavecinal.finanzas.seguridad.EscritorErrores;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {
    @Bean public SecurityFilterChain seguridadPublica(HttpSecurity seguridad,EscritorErrores errores) throws Exception {
        return seguridad.csrf(csrf->csrf.disable())
            .sessionManagement(sesion->sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).requestCache(cache->cache.disable())
            .authorizeHttpRequests(rutas->rutas.requestMatchers(HttpMethod.GET,"/actuator/health").permitAll()
                .requestMatchers("/api/v1/**").authenticated().anyRequest().denyAll())
            .oauth2ResourceServer(recurso->recurso.jwt(Customizer.withDefaults())
                .authenticationEntryPoint((solicitud,respuesta,error)->errores.escribir(respuesta,401,"SESION_INVALIDA","Inicia sesión para continuar.")))
            .exceptionHandling(excepciones->excepciones
                .authenticationEntryPoint((solicitud,respuesta,error)->errores.escribir(respuesta,401,"SESION_INVALIDA","Inicia sesión para continuar."))
                .accessDeniedHandler((solicitud,respuesta,error)->errores.escribir(respuesta,403,"ACCESO_DENEGADO","No tienes permiso para esta acción.")))
            .build();
    }
}
