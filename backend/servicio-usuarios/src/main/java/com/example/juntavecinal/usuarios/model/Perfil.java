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
    public boolean estaActivo() { return activo; }
    public PerfilPublico obtenerPerfilPublico() { return new PerfilPublico(idUsuario, nombreUsuario, nombre, rol); }
    public AutorizacionUsuario obtenerAutorizacion() { return new AutorizacionUsuario(idUsuario, nombre, rol, activo); }
}
