package com.example.juntavecinal.reservas.servicio;
import com.example.juntavecinal.reservas.model.*;
import com.example.juntavecinal.reservas.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.time.*;
import java.util.*;

@Service
@Transactional
public class ServicioReservas {
    private static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final List<LocalTime> HORARIOS = List.of(
        LocalTime.of(9,0), LocalTime.of(11,0), LocalTime.of(13,0), LocalTime.of(15,0), LocalTime.of(16,0), LocalTime.of(18,30));
    private final RepositorioReservas reservas;
    private final RepositorioUsuarios usuarios;
    private final RepositorioEventos eventos;
    private final Clock reloj;
    public ServicioReservas(RepositorioReservas reservas, RepositorioUsuarios usuarios, RepositorioEventos eventos, Clock reloj) {
        this.reservas = reservas; this.usuarios = usuarios; this.eventos = eventos; this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public PaginaResultados<ReservaVista> listar(UUID idUsuario, int pagina, int tamano) {
        var usuario = usuarios.obtenerAutorizacion(idUsuario);
        if (pagina < 0 || tamano < 1 || tamano > 100) throw datosInvalidos("La paginación no es válida.");
        var solicitudPagina = PageRequest.of(pagina, tamano, Sort.by(Sort.Order.desc("creadaEn"), Sort.Order.desc("id")));
        Page<Reserva> resultado = usuario.rol() == RolUsuario.VECINO
            ? reservas.listarPorSolicitante(idUsuario, solicitudPagina) : reservas.findAll(solicitudPagina);
        return new PaginaResultados<>(resultado.getContent().stream().map(Reserva::obtenerVista).toList(),
            pagina, tamano, resultado.getTotalElements());
    }
    @Transactional(readOnly = true)
    public DisponibilidadReserva obtenerDisponibilidad(UUID idUsuario, LocalDate fecha) {
        usuarios.obtenerAutorizacion(idUsuario);
        validarFecha(fecha);
        var ocupados = reservas.listarHorasPorEstado(fecha, EstadoReserva.APROBADA);
        return new DisponibilidadReserva(fecha, HORARIOS.stream().map(hora -> new BloqueDisponible(hora, !ocupados.contains(hora))).toList());
    }
    public ReservaVista solicitar(UUID idUsuario, SolicitudReserva solicitud) {
        var usuario = usuarios.obtenerAutorizacion(idUsuario);
        exigirRol(usuario, RolUsuario.VECINO);
        validarDatos(solicitud.fecha(), solicitud.hora(), solicitud.motivo());
        exigirBloqueDisponible(solicitud.fecha(), solicitud.hora());
        var reserva = new Reserva(idUsuario, usuario.nombre(), solicitud.fecha(), solicitud.hora(), solicitud.motivo().trim(), reloj.instant());
        return guardarConEvento(reserva, TipoEventoReserva.RESERVA_SOLICITADA, idUsuario);
    }
    public ReservaVista editar(UUID idUsuario, UUID id, EdicionReserva solicitud) {
        var usuario = usuarios.obtenerAutorizacion(idUsuario);
        exigirRol(usuario, RolUsuario.VECINO);
        var reserva = obtenerPropiaPendiente(idUsuario, id);
        exigirVersion(reserva, solicitud.version());
        validarDatos(solicitud.fecha(), solicitud.hora(), solicitud.motivo());
        exigirBloqueDisponible(solicitud.fecha(), solicitud.hora());
        reserva.editar(solicitud.fecha(), solicitud.hora(), solicitud.motivo().trim());
        return guardarConEvento(reserva, TipoEventoReserva.RESERVA_EDITADA, idUsuario);
    }
    public ReservaVista cancelar(UUID idUsuario, UUID id, VersionReserva solicitud) {
        var usuario = usuarios.obtenerAutorizacion(idUsuario);
        exigirRol(usuario, RolUsuario.VECINO);
        var reserva = obtenerPropiaPendiente(idUsuario, id);
        exigirVersion(reserva, solicitud.version());
        reserva.cambiarEstado(EstadoReserva.CANCELADA);
        return guardarConEvento(reserva, TipoEventoReserva.RESERVA_CANCELADA, idUsuario);
    }
    public ReservaVista decidir(UUID idUsuario, UUID id, DecisionReserva solicitud) {
        var usuario = usuarios.obtenerAutorizacion(idUsuario);
        exigirRol(usuario, RolUsuario.DIRECTIVA);
        if (solicitud.estado() != EstadoReserva.APROBADA && solicitud.estado() != EstadoReserva.RECHAZADA) {
            throw datosInvalidos("La directiva solo puede aprobar o rechazar una solicitud.");
        }
        var reserva = obtener(id);
        exigirPendiente(reserva);
        exigirVersion(reserva, solicitud.version());
        if (solicitud.estado() == EstadoReserva.APROBADA) {
            validarFecha(reserva.obtenerFecha());
            exigirBloqueDisponible(reserva.obtenerFecha(), reserva.obtenerHora());
        }
        reserva.cambiarEstado(solicitud.estado());
        return guardarConEvento(reserva, solicitud.estado() == EstadoReserva.APROBADA
            ? TipoEventoReserva.RESERVA_APROBADA : TipoEventoReserva.RESERVA_RECHAZADA, idUsuario);
    }
    @Transactional(readOnly = true)
    public ReservaVista obtenerParaFinanzas(UUID id) { return obtener(id).obtenerVista(); }

    private ReservaVista guardarConEvento(Reserva reserva, TipoEventoReserva tipo, UUID idActor) {
        var guardada = reservas.saveAndFlush(reserva);
        var vista = guardada.obtenerVista();
        eventos.registrar(tipo, vista, idActor);
        return vista;
    }
    private Reserva obtener(UUID id) {
        return reservas.findById(id).orElseThrow(() -> new FalloServicio(HttpStatus.NOT_FOUND, "RESERVA_NO_ENCONTRADA", "No se encontró la reserva."));
    }
    private Reserva obtenerPropiaPendiente(UUID idUsuario, UUID id) {
        var reserva = obtener(id);
        if (!idUsuario.equals(reserva.obtenerIdSolicitante())) {
            throw new FalloServicio(HttpStatus.NOT_FOUND, "RESERVA_NO_ENCONTRADA", "No se encontró la reserva.");
        }
        exigirPendiente(reserva);
        return reserva;
    }
    private void exigirPendiente(Reserva reserva) {
        if (reserva.obtenerEstado() != EstadoReserva.PENDIENTE) throw conflicto("La solicitud ya no está pendiente.");
    }
    private void exigirVersion(Reserva reserva, Long version) {
        if (version == null || version < 0) throw datosInvalidos("La versión no es válida.");
        if (reserva.obtenerVersion() != version) throw conflicto("La solicitud cambió. Actualiza los datos antes de continuar.");
    }
    private void exigirRol(AutorizacionUsuario usuario, RolUsuario rol) {
        if (usuario.rol() != rol) throw new FalloServicio(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "No tienes permiso para esta acción.");
    }
    private void validarFecha(LocalDate fecha) {
        if (fecha == null || fecha.isBefore(LocalDate.now(reloj.withZone(ZONA)))) throw datosInvalidos("Selecciona una fecha vigente.");
    }
    private void validarDatos(LocalDate fecha, LocalTime hora, String motivo) {
        validarFecha(fecha);
        if (hora == null || !HORARIOS.contains(hora)) throw datosInvalidos("Selecciona un bloque permitido.");
        if (motivo == null || motivo.isBlank() || motivo.length() > 300) throw datosInvalidos("Ingresa un motivo de hasta 300 caracteres.");
    }
    private void exigirBloqueDisponible(LocalDate fecha, LocalTime hora) {
        if (reservas.existeEnBloque(fecha, hora, EstadoReserva.APROBADA)) throw conflicto("El bloque ya está reservado.");
    }
    private FalloServicio datosInvalidos(String mensaje) { return new FalloServicio(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", mensaje); }
    private FalloServicio conflicto(String mensaje) { return new FalloServicio(HttpStatus.CONFLICT, "RESERVA_EN_CONFLICTO", mensaje); }
}
