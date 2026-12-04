package com.example.juntavecinal.finanzas.servicio;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.UUID;
@Service
public class ServicioFinanzas {
    private final RepositorioUsuarios usuarios;
    private final RepositorioReservas reservas;
    private final RepositorioMovimientos movimientos;
    private final ServicioRegistroContable registros;
    private final ServicioConsultasFinancieras consultas;
    private final GeneradorHuellas huellas;
    private final Clock reloj;
    public ServicioFinanzas(RepositorioUsuarios usuarios,RepositorioReservas reservas,RepositorioMovimientos movimientos,
        ServicioRegistroContable registros,ServicioConsultasFinancieras consultas,GeneradorHuellas huellas,Clock reloj) {
        this.usuarios=usuarios;this.reservas=reservas;this.movimientos=movimientos;this.registros=registros;
        this.consultas=consultas;this.huellas=huellas;this.reloj=reloj;
    }
    public ResultadoRegistro registrarMovimiento(UUID idUsuario,UUID clave,SolicitudMovimiento solicitud) {
        exigirTesoreria(usuarios.obtenerAutorizacion(idUsuario));
        validarClave(clave);
        validarMonto(solicitud.montoEnPesos());
        if(solicitud.titulo()==null || solicitud.titulo().isBlank() || solicitud.titulo().length()>120
            || solicitud.categoria()==null || solicitud.categoria().isBlank() || solicitud.categoria().length()>80 || solicitud.tipo()==null) {
            throw datosInvalidos("Ingresa una descripción, categoría y tipo válidos.");
        }
        String huella=huellas.movimiento(solicitud);
        var existente=movimientos.buscarPorClave(idUsuario,clave);
        if(existente.isPresent()) return registros.resolverReintento(existente.get(),huella);
        return registros.registrar(new DatosRegistro(solicitud.titulo().trim(),solicitud.categoria().trim(),solicitud.montoEnPesos(),
            fechaActual(),solicitud.tipo(),null,idUsuario,clave,huella,null));
    }
    public ResultadoRegistro registrarPago(UUID idUsuario,UUID idReserva,UUID clave,SolicitudPago solicitud) {
        exigirTesoreria(usuarios.obtenerAutorizacion(idUsuario));
        validarClave(clave);
        validarMonto(solicitud.montoEnPesos());
        String huella=huellas.pago(idReserva,solicitud.montoEnPesos());
        var existente=movimientos.buscarPorClave(idUsuario,clave);
        if(existente.isPresent()) return registros.resolverReintento(existente.get(),huella);
        var reserva=reservas.obtenerReserva(idReserva);
        if(reserva.estado()!=EstadoReserva.APROBADA) {
            throw new FalloServicio(HttpStatus.CONFLICT,"RESERVA_NO_APROBADA","Solo se puede registrar el pago de una reserva aprobada.");
        }
        String titulo="Arriendo · "+reserva.motivo();
        titulo=titulo.substring(0,titulo.offsetByCodePoints(0,Math.min(120,titulo.codePointCount(0,titulo.length()))));
        return registros.registrar(new DatosRegistro(titulo,"Pago de arriendo",solicitud.montoEnPesos(),
            fechaActual(),TipoMovimiento.INGRESO,idReserva,idUsuario,clave,huella,reserva.idSolicitante()));
    }
    public EstadoPagoReserva obtenerEstadoPago(UUID idUsuario,UUID idReserva) {
        var usuario=usuarios.obtenerAutorizacion(idUsuario);
        var reserva=reservas.obtenerReserva(idReserva);
        if(usuario.rol()==RolUsuario.VECINO && !idUsuario.equals(reserva.idSolicitante())) {
            throw new FalloServicio(HttpStatus.NOT_FOUND,"RESERVA_NO_ENCONTRADA","No se encontró la reserva.");
        }
        return new EstadoPagoReserva(idReserva,movimientos.existePago(idReserva));
    }
    public ResumenFinanciero obtenerResumen(UUID idUsuario,YearMonth mes) {
        var usuario=usuarios.obtenerAutorizacion(idUsuario);
        validarMes(mes);
        return consultas.resumir(mes,usuario.rol());
    }
    public PaginaResultados<MovimientoVista> listarMovimientos(UUID idUsuario,YearMonth mes,int pagina,int tamano) {
        var usuario=usuarios.obtenerAutorizacion(idUsuario);
        if(usuario.rol()==RolUsuario.VECINO) throw accesoDenegado();
        validarMes(mes);
        if(pagina<0 || tamano<1 || tamano>100) throw datosInvalidos("La paginación no es válida.");
        return consultas.listar(mes,pagina,tamano);
    }
    private LocalDate fechaActual() { return LocalDate.now(reloj.withZone(ZoneId.of("America/Santiago"))); }
    private void validarMes(YearMonth mes) {
        if(mes==null || mes.getYear()<1900 || mes.getYear()>9998) throw datosInvalidos("El mes no es válido.");
    }
    private void exigirTesoreria(AutorizacionUsuario usuario) { if(usuario.rol()!=RolUsuario.TESORERIA) throw accesoDenegado(); }
    private void validarClave(UUID clave) { if(clave==null) throw datosInvalidos("Falta la clave de reintento."); }
    private void validarMonto(Long monto) { if(monto==null || monto<=0) throw datosInvalidos("Ingresa un monto entero mayor que cero."); }
    private FalloServicio datosInvalidos(String mensaje) { return new FalloServicio(HttpStatus.BAD_REQUEST,"DATOS_INVALIDOS",mensaje); }
    private FalloServicio accesoDenegado() { return new FalloServicio(HttpStatus.FORBIDDEN,"ACCESO_DENEGADO","No tienes permiso para esta acción."); }
}
