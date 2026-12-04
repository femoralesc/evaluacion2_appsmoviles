package com.example.juntavecinal.finanzas.configuracion;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(PropiedadesEntregaAvisos.class)
public class ConfiguracionEntregaAvisos {}
