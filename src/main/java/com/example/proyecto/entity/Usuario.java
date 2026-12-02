package com.example.proyecto.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idUsuario;

    private String nombre;

    private String correo;

    private String password;

    private String rol;

    private String estado = "Activo";

    // Universidad del usuario
    @ManyToOne
    @JoinColumn(name = "id_universidad")
    private Universidad universidad;

    // Facultad del usuario
    private String facultad;

    // Sprint 9 – Portal del graduado: cuenta de rol "Graduado" ligada a su registro
    @OneToOne
    @JoinColumn(name = "id_graduado", unique = true)
    private Graduado graduado;

    // Contraseña temporal generada por el sistema: se debe cambiar en el primer inicio de sesión
    @Column(name = "debe_cambiar_clave", nullable = false)
    private boolean debeCambiarClave;

    public boolean isDebeCambiarClave() {
        return debeCambiarClave;
    }

    public void setDebeCambiarClave(boolean debeCambiarClave) {
        this.debeCambiarClave = debeCambiarClave;
    }

    public Graduado getGraduado() {
        return graduado;
    }

    public void setGraduado(Graduado graduado) {
        this.graduado = graduado;
    }


    // ==========================================
    // GETTERS Y SETTERS
    // ==========================================

    public Integer getidUsuario() {
        return idUsuario;
    }

    public void setidUsuario(Integer id) {
        this.idUsuario = id;
    }


    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }


    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }


    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }


    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }


    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }


    public Universidad getUniversidad() {
        return universidad;
    }

    public void setUniversidad(Universidad universidad) {
        this.universidad = universidad;
    }


    public String getFacultad() {
        return facultad;
    }

    public void setFacultad(String facultad) {
        this.facultad = facultad;
    }
}