package com.example.juntavecinal.reservas.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "solicitudes", schema = "reservas")
public class Reserva {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "id_solicitante", nullable = false)
    private UUID idSolicitante;
    @Column(name = "nombre_solicitante", nullable = false, length = 120)
    private String nombreSolicitante;
    @Column(nullable = false) private LocalDate fecha;
    @Column(nullable = false) private LocalTime hora;
    @Column(nullable = false, length = 300) private String motivo;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private EstadoReserva estado;
    @Column(name = "creada_en", nullable = false) private Instant creadaEn;
    @Version private long version;

    protected Reserva() {}
    public Reserva(UUID idSolicitante, String nombreSolicitante, LocalDate fecha, LocalTime hora, String motivo, Instant creadaEn) {
        this.idSolicitante = idSolicitante;
        this.nombreSolicitante = nombreSolicitante;
        this.fecha = fecha;
        this.hora = hora;
        this.motivo = motivo;
        this.estado = EstadoReserva.PENDIENTE;
        this.creadaEn = creadaEn;
    }
    public UUID obtenerId() { return id; }
    public UUID obtenerIdSolicitante() { return idSolicitante; }
    public LocalDate obtenerFecha() { return fecha; }
    public LocalTime obtenerHora() { return hora; }
    public EstadoReserva obtenerEstado() { return estado; }
    public long obtenerVersion() { return version; }
    public void editar(LocalDate fecha, LocalTime hora, String motivo) {
        this.fecha = fecha; this.hora = hora; this.motivo = motivo;
    }
    public void cambiarEstado(EstadoReserva estado) { this.estado = estado; }
    public ReservaVista obtenerVista() {
        return new ReservaVista(id, idSolicitante, nombreSolicitante, fecha, hora, motivo, estado, creadaEn, version);
    }
}
