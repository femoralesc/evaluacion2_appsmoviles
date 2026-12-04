package com.example.juntavecinal.finanzas.servicio;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ServicioRegistroContable {
    private final RepositorioMovimientos movimientos;
    private final RepositorioEventos eventos;
    public ServicioRegistroContable(RepositorioMovimientos movimientos,RepositorioEventos eventos) { this.movimientos=movimientos;this.eventos=eventos; }
    @Transactional
    public ResultadoRegistro registrar(DatosRegistro datos) {
        var nuevo=movimientos.insertarSiAusente(datos);
        if(nuevo.isEmpty()) {
            var existente=movimientos.buscarPorClave(datos.idRegistrador(),datos.claveIdempotencia())
                .orElseThrow(FalloServicio::dependenciaNoDisponible);
            return resolverReintento(existente,datos.huellaSolicitud());
        }
        eventos.registrar(nuevo.get(),datos.idSolicitante());
        return new ResultadoRegistro(nuevo.get().obtenerVista(),true);
    }
    public ResultadoRegistro resolverReintento(MovimientoFinanciero existente,String huella) {
        if(!existente.huellaSolicitud().equals(huella)) {
            throw new FalloServicio(HttpStatus.CONFLICT,"CLAVE_REUTILIZADA","La clave de reintento ya se utilizó con otros datos.");
        }
        return new ResultadoRegistro(existente.obtenerVista(),false);
    }
}
