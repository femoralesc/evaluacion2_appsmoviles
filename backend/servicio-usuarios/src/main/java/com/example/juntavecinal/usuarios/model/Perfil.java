package com.example.juntavecinal.usuarios.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "perfiles", schema = "usuarios")
public class Perfil {
    @Id @Column(name = "id_usuario")
    private UUID idUsuario;
    @Column(name = "nombre_usuario", nullable = false, length = 50)
    private String nombreUsuario;
    @Column(nullable = false, length = 120)
    private String nombre;
    @Column(name = "correo_autenticacion", nullable = false, length = 254)
    private String correoAutenticacion;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private RolUsuario rol;
    @Column(nullable = false)
    private boolean activo;
    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;
    @Enumerated(EnumType.STRING) @Column(name = "estado_registro", nullable = false, length = 20)
    private EstadoRegistro estadoRegistro = EstadoRegistro.APROBADA;
    @Column(name = "revisado_por")
    private UUID revisadoPor;
    @Column(name = "revisado_en")
    private Instant revisadoEn;
    @Column(name = "motivo_rechazo", length = 300)
    private String motivoRechazo;
    @Version @Column(nullable = false)
    private long version;

    protected Perfil() {}
    public Perfil(UUID idUsuario, String nombreUsuario, String nombre, String correoAutenticacion, RolUsuario rol, boolean activo) {
        this.idUsuario = idUsuario;
        this.nombreUsuario = nombreUsuario;
        this.nombre = nombre;
        this.correoAutenticacion = correoAutenticacion;
        this.rol = rol;
        this.activo = activo;
        this.creadoEn = Instant.now();
    }
    public UUID obtenerIdUsuario() { return idUsuario; }
    public String obtenerCorreoAutenticacion() { return correoAutenticacion; }
    public boolean estaActivo() { return activo && estadoRegistro == EstadoRegistro.APROBADA; }
    public EstadoRegistro obtenerEstadoRegistro() { return estadoRegistro; }
    public String obtenerNombreUsuario() { return nombreUsuario; }
    public long obtenerVersion() { return version; }
    public static Perfil vecinoPendiente(UUID idUsuario, SolicitudRegistro solicitud) {
        var perfil = new Perfil(idUsuario, solicitud.nombreUsuario(), solicitud.nombre(), solicitud.correo(), RolUsuario.VECINO, false);
        perfil.estadoRegistro = EstadoRegistro.PENDIENTE;
        return perfil;
    }
    public RegistroVecino obtenerRegistro() {
        return new RegistroVecino(idUsuario, nombreUsuario, nombre, correoAutenticacion, estadoRegistro, creadoEn, version);
    }
    public void decidirRegistro(EstadoRegistro estado, String motivo, UUID responsable) {
        if (estadoRegistro != EstadoRegistro.PENDIENTE || rol != RolUsuario.VECINO)
            throw new IllegalStateException("El registro ya fue resuelto.");
        if (estado != EstadoRegistro.APROBADA && estado != EstadoRegistro.RECHAZADA)
            throw new IllegalArgumentException("La decisión no es válida.");
        estadoRegistro = estado;
        activo = estado == EstadoRegistro.APROBADA;
        revisadoPor = responsable;
        revisadoEn = Instant.now();
        motivoRechazo = estado == EstadoRegistro.RECHAZADA ? motivo : null;
    }
    public PerfilPublico obtenerPerfilPublico() { return new PerfilPublico(idUsuario, nombreUsuario, nombre, rol); }
    public AutorizacionUsuario obtenerAutorizacion() { return new AutorizacionUsuario(idUsuario, nombre, rol, estaActivo()); }
}
