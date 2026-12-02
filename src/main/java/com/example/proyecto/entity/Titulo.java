
package com.example.proyecto.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "titulo")
public class Titulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_titulo")
    private Integer idTitulo;

    @ManyToOne
    @JoinColumn(name = "id_graduado", nullable = false)
    private Graduado graduado;

    @ManyToOne
    @JoinColumn(name = "id_rector")
    private Usuario rector;

    @ManyToOne
    @JoinColumn(name = "id_universidad", nullable = false)
    private Universidad universidad;

    @Column(name = "carrera", nullable = false)
    private String carrera;

    @Column(name = "fecha_emision", nullable = false)
    private String fecha_emision;

    @Column(name = "estado", nullable = false)
    private String estado;

    @Column(name = "codigo_verificacion", nullable = false, unique = true)
    private String codigo_verificacion;

    @Lob
    @Column(name = "firma", columnDefinition = "MEDIUMBLOB")
    private byte[] firma;

    // Motivo por el que el Rector devolvió el título al Secretario (estado Devuelto)
    @Column(name = "motivo_devolucion", length = 500)
    private String motivoDevolucion;

    public String getMotivoDevolucion() {
        return motivoDevolucion;
    }

    public void setMotivoDevolucion(String motivoDevolucion) {
        this.motivoDevolucion = motivoDevolucion;
    }

    public Integer getIdTitulo() {
        return idTitulo;
    }

    public void setIdTitulo(Integer idTitulo) {
        this.idTitulo = idTitulo;
    }

    public Graduado getGraduado() {
        return graduado;
    }

    public void setGraduado(Graduado graduado) {
        this.graduado = graduado;
    }

    public Usuario getRector() {
        return rector;
    }

    public void setRector(Usuario rector) {
        this.rector = rector;
    }

    public Universidad getUniversidad() {
        return universidad;
    }

    public void setUniversidad(Universidad universidad) {
        this.universidad = universidad;
    }

    public String getCarrera() {
        return carrera;
    }

    public void setCarrera(String carrera) {
        this.carrera = carrera;
    }

    public String getFecha_emision() {
        return fecha_emision;
    }

    public void setFecha_emision(String fecha_emision) {
        this.fecha_emision = fecha_emision;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getCodigo_verificacion() {
        return codigo_verificacion;
    }

    public void setCodigo_verificacion(String codigo_verificacion) {
        this.codigo_verificacion = codigo_verificacion;
    }

    public byte[] getFirma() {
        return firma;
    }

    public void setFirma(byte[] firma) {
        this.firma = firma;
    }
}
