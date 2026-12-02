package com.example.proyecto.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "carrera")
public class Carrera {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_carrera")
    private Integer idCarrera;

    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @Column(name = "duracion_anios")
    private Integer duracionAnos;

    @Column(name = "grado", length = 100)
    private String grado;

    @Column(name = "modalidad")
    private String modalidad;

    @Column(name = "estado")
    private String estado = "Activa";

    @ManyToOne
    @JoinColumn(name = "id_facultad", nullable = false)
    private Facultad facultad;


    // Constructor vacío
    public Carrera() {
    }


    // Getters y Setters

    public Integer getIdCarrera() {
        return idCarrera;
    }

    public void setIdCarrera(Integer idCarrera) {
        this.idCarrera = idCarrera;
    }


    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }


    public Integer getDuracionAnos() {
        return duracionAnos;
    }

    public void setDuracionAnos(Integer duracionAnos) {
        this.duracionAnos = duracionAnos;
    }


    public String getGrado() {
        return grado;
    }

    public void setGrado(String grado) {
        this.grado = grado;
    }


    public String getModalidad() {
        return modalidad;
    }

    public void setModalidad(String modalidad) {
        this.modalidad = modalidad;
    }


    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }


    public Facultad getFacultad() {
        return facultad;
    }

    public void setFacultad(Facultad facultad) {
        this.facultad = facultad;
    }
}