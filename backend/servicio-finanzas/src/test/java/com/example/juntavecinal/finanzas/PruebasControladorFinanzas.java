package com.example.juntavecinal.finanzas;
import com.example.juntavecinal.finanzas.configuracion.ConfiguracionSeguridad;
import com.example.juntavecinal.finanzas.controlador.ControladorFinanzas;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.seguridad.EscritorErrores;
import com.example.juntavecinal.finanzas.servicio.ServicioFinanzas;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.time.*;
import java.util.*;
import java.math.BigInteger;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ControladorFinanzas.class)
@Import({ConfiguracionSeguridad.class,EscritorErrores.class})
@TestPropertySource(properties="spring.config.import=")
class PruebasControladorFinanzas {
    @Autowired private MockMvc interfaz;
    @MockitoBean private ServicioFinanzas servicio;
    @MockitoBean private JwtDecoder decodificador;
    private static final String VALIDO="{\"titulo\":\"Agua\",\"categoria\":\"Servicios\",\"montoEnPesos\":15000,\"tipo\":\"GASTO\"}";
    @Test void exigeSesion() throws Exception {
        interfaz.perform(get("/api/v1/movimientos?mes=2026-12")).andExpect(status().isUnauthorized());
    }
    @Test void exigeClaveDeIdempotencia() throws Exception {
        interfaz.perform(post("/api/v1/movimientos").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(VALIDO))
            .andExpect(status().isBadRequest());
    }
    @Test void rechazaMontoDecimalSinTruncarlo() throws Exception {
        interfaz.perform(post("/api/v1/movimientos").with(jwt()).header("Idempotency-Key",UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
            .content(VALIDO.replace("15000","15000.50"))).andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }
    @Test void rechazaMontoCero() throws Exception {
        interfaz.perform(post("/api/v1/movimientos").with(jwt()).header("Idempotency-Key",UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
            .content(VALIDO.replace("15000","0"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erroresCampos.montoEnPesos").exists());
    }
    @Test void noAceptaIdDeReservaEnUnMovimientoManual() throws Exception {
        String datos=VALIDO.substring(0,VALIDO.length()-1)+",\"idReserva\":\""+UUID.randomUUID()+"\"}";
        interfaz.perform(post("/api/v1/movimientos").with(jwt()).header("Idempotency-Key",UUID.randomUUID())
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }
    @Test void validaElFormatoDelMes() throws Exception {
        interfaz.perform(get("/api/v1/finanzas/resumen?mes=2026-99").with(jwt().jwt(valor->valor.subject(UUID.randomUUID().toString()))))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("MES_INVALIDO"));
    }
    @Test void registroCreadoDevuelve201YNoFiltraLaHuella() throws Exception {
        UUID actor=UUID.randomUUID(),clave=UUID.randomUUID();
        var vista=new MovimientoVista(UUID.randomUUID(),"Agua","Servicios",15000,LocalDate.of(2026,12,3),TipoMovimiento.GASTO,null,actor,Instant.now());
        when(servicio.registrarMovimiento(eq(actor),eq(clave),any())).thenReturn(new ResultadoRegistro(vista,true));
        interfaz.perform(post("/api/v1/movimientos").with(jwt().jwt(valor->valor.subject(actor.toString())))
            .header("Idempotency-Key",clave).contentType(MediaType.APPLICATION_JSON).content(VALIDO))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.montoEnPesos").value(15000))
            .andExpect(jsonPath("$.huellaSolicitud").doesNotExist()).andExpect(jsonPath("$.claveIdempotencia").doesNotExist());
    }
    @Test void reintentoDevuelve200() throws Exception {
        UUID actor=UUID.randomUUID();
        var vista=new MovimientoVista(UUID.randomUUID(),"Agua","Servicios",15000,LocalDate.of(2026,12,3),TipoMovimiento.GASTO,null,actor,Instant.now());
        when(servicio.registrarMovimiento(any(),any(),any())).thenReturn(new ResultadoRegistro(vista,false));
        interfaz.perform(post("/api/v1/movimientos").with(jwt().jwt(valor->valor.subject(actor.toString())))
            .header("Idempotency-Key",UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(VALIDO))
            .andExpect(status().isOk());
    }
    @Test void pagoDuplicadoEnPostgresDevuelve409SinDetallesSql() throws Exception {
        when(servicio.registrarPago(any(),any(),any(),any())).thenThrow(new DataIntegrityViolationException("Detalle SQL privado"));
        interfaz.perform(post("/api/v1/reservas/"+UUID.randomUUID()+"/pago")
            .with(jwt().jwt(valor->valor.subject(UUID.randomUUID().toString())))
            .header("Idempotency-Key",UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content("{\"montoEnPesos\":1000}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("REGISTRO_EN_CONFLICTO"))
            .andExpect(jsonPath("$.mensaje").value("La reserva ya tiene un pago o la clave de reintento está en uso."));
    }
    @Test void resumenNoContieneDetalleNiIdentidades() throws Exception {
        when(servicio.obtenerResumen(any(),any())).thenReturn(new ResumenFinanciero("2026-12",BigInteger.ZERO,BigInteger.ZERO,BigInteger.ZERO,Map.of(),Map.of(),false,false));
        interfaz.perform(get("/api/v1/finanzas/resumen?mes=2026-12").with(jwt().jwt(valor->valor.subject(UUID.randomUUID().toString()))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.movimientos").doesNotExist())
            .andExpect(jsonPath("$.idRegistrador").doesNotExist()).andExpect(jsonPath("$.puedeVerDetalle").value(false));
    }
}
