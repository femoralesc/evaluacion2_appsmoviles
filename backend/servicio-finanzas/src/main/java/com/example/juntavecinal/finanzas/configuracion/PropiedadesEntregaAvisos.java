package com.example.juntavecinal.finanzas.configuracion;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("avisos.entrega")
public record PropiedadesEntregaAvisos(@Min(1) @Max(20) int maxIntentos, @Min(1) @Max(100) int lote,
    @Min(1) @Max(3600) int esperaBaseSegundos, @Min(1) @Max(86400) int esperaMaximaSegundos) {
    @AssertTrue(message="La espera máxima no puede ser menor que la espera base.")
    public boolean isEsperaValida() { return esperaMaximaSegundos>=esperaBaseSegundos; }
}
